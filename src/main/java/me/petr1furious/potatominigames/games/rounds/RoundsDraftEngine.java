package me.petr1furious.potatominigames.games.rounds;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Pure Java card draft engine managing decks, structured offers, and shared-pool drafts. */
final class RoundsDraftEngine {
    static final int CHOICE_COUNT = 4;
    static final double COUNTERPICK_CHANCE = 0.60;

    /** Sequential shared-pool draft state where N players pick from N + 1 cards in turn order. */
    static final class SharedDraftState {
        final List<UUID> pickOrder;
        int currentIndex;
        final List<RoundsCard> pool;
        final Map<Integer, UUID> claimedBy = new LinkedHashMap<>();

        SharedDraftState(List<UUID> pickOrder, List<RoundsCard> pool) {
            this.pickOrder = List.copyOf(pickOrder);
            this.pool = List.copyOf(pool);
        }

        UUID currentPicker() {
            return isDone() ? null : pickOrder.get(currentIndex);
        }

        boolean isDone() {
            return currentIndex >= pickOrder.size();
        }

        boolean isAvailable(int slotIndex) {
            return slotIndex >= 0 && slotIndex < pool.size() && !claimedBy.containsKey(slotIndex);
        }

        int remainingCount() {
            return Math.max(0, pool.size() - claimedBy.size());
        }
    }

    enum LobbyThreat {
        FIRE(
                RoundsCard.EL_PYRO_SKIN,
                RoundsCard.W_FLAME_BOW,
                RoundsCard.EL_IGNITE_CRIT,
                RoundsCard.PERK_FLAME_DASH),
        RANGED_SPAM(
                RoundsCard.META_ADAPTIVE_ARMOR,
                RoundsCard.W_FLAME_BOW,
                RoundsCard.W_RAIL_CROSSBOW,
                RoundsCard.W_FROST_ORBS,
                RoundsCard.W_HARPOON,
                RoundsCard.PHY_MULTISHOT),
        HEAVY_BURST(
                RoundsCard.BLD_REVENGE,
                RoundsCard.W_MACE_WIND,
                RoundsCard.W_BLOOD_AXE,
                RoundsCard.W_RAIL_CROSSBOW,
                RoundsCard.AIR_METEOR,
                RoundsCard.PHY_WALL_SLAM,
                RoundsCard.BLD_GLASS_CANNON),
        TRAPS_CONTROL(
                RoundsCard.PHY_BREAKER,
                RoundsCard.W_SPIDER_COCOON,
                RoundsCard.PHY_MINE_WOOL,
                RoundsCard.W_TNT_SATCHEL,
                RoundsCard.W_FROST_ORBS),
        SUSTAIN_HEAL(
                RoundsCard.EL_VENOM_TIPS,
                RoundsCard.W_SOUL_SCYTHE,
                RoundsCard.W_BLOOD_AXE,
                RoundsCard.BLD_SANGUINE_SHIELD),
        BUFFS_ABS(
                RoundsCard.META_DISPELLER,
                RoundsCard.W_BLINK_DAGGER,
                RoundsCard.W_KATANA,
                RoundsCard.BLD_SANGUINE_SHIELD,
                RoundsCard.POS_SHADOW_STEP),
        PHYSICAL_SHIELD(RoundsCard.PHY_PIERCE_SHOT, RoundsCard.W_AEGIS_SHIELD);

        final RoundsCard counterCard;
        final String hintKey;
        final Set<RoundsCard> triggers;

        LobbyThreat(RoundsCard counterCard, RoundsCard... triggers) {
            this.counterCard = counterCard;
            this.hintKey = "rounds.counter." + name().toLowerCase(Locale.ROOT);
            EnumSet<RoundsCard> set = EnumSet.noneOf(RoundsCard.class);
            Collections.addAll(set, triggers);
            this.triggers = Set.copyOf(set);
        }

        boolean matches(PlayerDeck deck) {
            if (deck == null) return false;
            for (RoundsCard card : triggers) {
                if (deck.has(card)) return true;
            }
            return false;
        }
    }

    /** Player's drafted weapons (capped at {@link RoundsBalance#MAX_WEAPONS}) and stacked perks. */
    static final class PlayerDeck {
        final List<RoundsCard> weapons = new ArrayList<>();
        final Map<RoundsCard, Integer> perks = new LinkedHashMap<>();

        int stacks(RoundsCard card) {
            if (card == null) return 0;
            if (card.isWeapon()) return weapons.contains(card) ? 1 : 0;
            return perks.getOrDefault(card, 0);
        }

        boolean has(RoundsCard card) {
            return stacks(card) > 0;
        }

        List<RoundsCard> weapons() {
            return List.copyOf(weapons);
        }

        Map<RoundsCard, Integer> perks() {
            return Collections.unmodifiableMap(new LinkedHashMap<>(perks));
        }

        List<RoundsCard> allCards() {
            List<RoundsCard> all = new ArrayList<>(weapons.size() + perks.size());
            all.addAll(weapons);
            all.addAll(perks.keySet());
            return List.copyOf(all);
        }

        int cursedCount() {
            int count = 0;
            for (RoundsCard w : weapons) {
                if (w.isCursed()) count++;
            }
            for (Map.Entry<RoundsCard, Integer> entry : perks.entrySet()) {
                if (entry.getKey().isCursed()) count += entry.getValue();
            }
            return count;
        }

        int weaponCount() {
            return weapons.size();
        }

        int activeGadgetPerkCount() {
            int count = 0;
            for (RoundsCard perk : perks.keySet()) {
                if (perk.isActiveGadgetPerk()) count++;
            }
            return count;
        }

        int totalCardCount() {
            int total = weapons.size();
            for (int count : perks.values()) {
                total += count;
            }
            return total;
        }

        boolean hasCheatDeath() {
            for (RoundsCard perk : perks.keySet()) {
                if (perk.isCheatDeath()) return true;
            }
            return false;
        }

        boolean hasMeleeWeapon() {
            for (RoundsCard w : weapons) {
                if (w.isMeleeWeapon()) return true;
            }
            return false;
        }

        boolean hasProjectileWeapon() {
            for (RoundsCard w : weapons) {
                if (w.isProjectileWeapon()) return true;
            }
            return false;
        }

        boolean hasPrimaryProjectileWeapon() {
            for (RoundsCard w : weapons) {
                if (w.isPrimaryProjectileWeapon()) return true;
            }
            return false;
        }

        boolean supportsMultishot() {
            for (RoundsCard w : weapons) {
                if (w.supportsMultishot()) return true;
            }
            return false;
        }

        boolean supportsRicochet() {
            for (RoundsCard w : weapons) {
                if (w.supportsRicochet()) return true;
            }
            return false;
        }

        boolean supportsLongshot() {
            for (RoundsCard w : weapons) {
                if (w.supportsLongshot()) return true;
            }
            return false;
        }

        boolean supportsRecoilFlight() {
            for (RoundsCard w : weapons) {
                if (w.supportsRecoilFlight()) return true;
            }
            return false;
        }

        boolean supportsEnderShot() {
            for (RoundsCard w : weapons) {
                if (w.supportsEnderShot()) return true;
            }
            return false;
        }

        boolean supportsWoolPierce() {
            for (RoundsCard w : weapons) {
                if (w.supportsWoolPierce()) return true;
            }
            return false;
        }

        boolean hasAccelerableCd() {
            for (RoundsCard card : allCards()) {
                if (card.hasAccelerableCd()) return true;
            }
            return false;
        }

        boolean hasMobilitySource() {
            for (RoundsCard card : allCards()) {
                if (card.isMobilitySource()) return true;
            }
            return false;
        }

        boolean hasStatusSource() {
            for (RoundsCard card : allCards()) {
                if (card.isStatusSource()) return true;
            }
            return false;
        }

        boolean hasHeavyCurseIncompatible() {
            for (RoundsCard card : allCards()) {
                if (card.isHeavyCurseIncompatible()) return true;
            }
            return false;
        }

        Set<CardTag> ownedTags() {
            EnumSet<CardTag> tags = EnumSet.noneOf(CardTag.class);
            for (RoundsCard w : weapons) {
                tags.addAll(w.tags);
            }
            for (RoundsCard p : perks.keySet()) {
                tags.addAll(p.tags);
            }
            return Set.copyOf(tags);
        }

        void addCard(RoundsCard card) {
            if (card == null) return;
            if (card.isWeapon()) {
                if (weapons.contains(card)) return;
                if (weapons.size() >= RoundsBalance.MAX_WEAPONS) {
                    weapons.removeFirst();
                }
                weapons.add(card);
            } else {
                int current = perks.getOrDefault(card, 0);
                if (current < card.maxStacks) {
                    perks.put(card, current + 1);
                }
            }
        }
    }

    /** Per-player active draft session state. */
    static final class DraftState {
        final UUID playerId;
        int picksRemaining;
        int totalPicks;
        int rerollsRemaining;
        boolean weaponOnlyCurrentPick;
        List<RoundsCard> currentOffer = List.of();
        Map<LobbyThreat, Integer> threatSnapshot = Map.of();
        final Map<RoundsCard, String> offerCounterHints = new LinkedHashMap<>();

        DraftState(UUID playerId) {
            this.playerId = Objects.requireNonNull(playerId, "playerId");
        }

        boolean done() {
            return picksRemaining <= 0;
        }

        int currentPickNumber() {
            return totalPicks - picksRemaining + 1;
        }
    }

    private record WeightedCard(RoundsCard card, double weight) {}

    private record CounterOption(LobbyThreat threat, RoundsCard card, int votes) {}

    private final RoundsMode mode;
    private final Random random;
    private final Map<UUID, PlayerDeck> decks = new LinkedHashMap<>();
    private final Map<UUID, DraftState> states = new LinkedHashMap<>();
    private boolean starterPhase;
    private SharedDraftState sharedState;

    RoundsDraftEngine(RoundsMode mode, Random random) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.random = random != null ? random : new Random();
    }

    PlayerDeck deck(UUID id) {
        return decks.computeIfAbsent(id, ignored -> new PlayerDeck());
    }

    DraftState state(UUID id) {
        return states.get(id);
    }

    SharedDraftState sharedState() {
        return sharedState;
    }

    void beginStarterDraft(Collection<UUID> players) {
        starterPhase = true;
        sharedState = null;
        for (UUID id : players) {
            if (id == null) continue;
            PlayerDeck deck = deck(id);
            DraftState state = new DraftState(id);
            state.totalPicks = mode.starterTotalPicks();
            state.picksRemaining = state.totalPicks;
            state.rerollsRemaining = 0;
            state.weaponOnlyCurrentPick = mode.starterWeaponPicks > 0;
            state.threatSnapshot = Map.of();
            state.offerCounterHints.clear();
            state.currentOffer =
                    rollOfferInternal(
                            deck,
                            state.weaponOnlyCurrentPick,
                            true,
                            false,
                            false,
                            RoundsBalance.STARTER_CHOICE_COUNT,
                            Set.of(),
                            state.threatSnapshot,
                            state.offerCounterHints);
            states.put(id, state);
        }
    }

    SharedDraftState beginSharedBetweenDraft(List<UUID> pickOrder, RoundsStandings standings) {
        starterPhase = false;
        List<UUID> order = new ArrayList<>();
        if (pickOrder != null) {
            for (UUID id : pickOrder) {
                if (id != null && !order.contains(id)) {
                    deck(id);
                    order.add(id);
                }
            }
        }
        int n = order.size();
        if (n == 0) {
            sharedState = new SharedDraftState(List.of(), List.of());
            return sharedState;
        }

        int poolSize = n + 1;
        boolean disallowNonDuel = mode.duel || n == 2;
        List<RoundsCard> eligiblePerks = new ArrayList<>();
        List<RoundsCard> eligibleWeapons = new ArrayList<>();

        for (RoundsCard card : RoundsCard.activeValues()) {
            if (disallowNonDuel && !card.duelAllowed) continue;
            if (card.isWeapon()) {
                if (anyCanDraftWeapon(order, card)) {
                    eligibleWeapons.add(card);
                }
            } else if (isSharedPerkEligible(order, card)) {
                eligiblePerks.add(card);
            }
        }

        List<RoundsCard> pool = new ArrayList<>(poolSize);
        boolean includeWeapon =
                !eligibleWeapons.isEmpty() && (n >= 4 || (n == 3 && random.nextBoolean()));
        if (includeWeapon) {
            RoundsCard weapon = pickSharedCard(order, eligibleWeapons);
            if (weapon != null) {
                pool.add(weapon);
            }
        }

        int maxCursedInPool = Math.max(1, poolSize / 4);
        int cursedCount = 0;
        while (pool.size() < poolSize && !eligiblePerks.isEmpty()) {
            List<RoundsCard> candidates = new ArrayList<>(eligiblePerks.size());
            for (RoundsCard perk : eligiblePerks) {
                if (perk.isCursed() && cursedCount >= maxCursedInPool) continue;
                candidates.add(perk);
            }
            if (candidates.isEmpty()) {
                candidates = eligiblePerks;
            }
            RoundsCard picked = pickSharedCard(order, candidates);
            if (picked == null) break;
            pool.add(picked);
            eligiblePerks.remove(picked);
            if (picked.isCursed()) {
                cursedCount++;
            }
        }

        Collections.shuffle(pool, random);
        sharedState = new SharedDraftState(order, pool);
        return sharedState;
    }

    RoundsCard pickShared(UUID playerId, int slotIndex) {
        if (sharedState == null || sharedState.isDone() || playerId == null) return null;
        if (!playerId.equals(sharedState.currentPicker())) return null;
        if (!sharedState.isAvailable(slotIndex)) return null;
        RoundsCard chosen = sharedState.pool.get(slotIndex);
        sharedState.claimedBy.put(slotIndex, playerId);
        deck(playerId).addCard(chosen);
        sharedState.currentIndex++;
        return chosen;
    }

    RoundsCard autoPickCurrentShared() {
        if (sharedState == null || sharedState.isDone()) return null;
        UUID picker = sharedState.currentPicker();
        if (picker == null) return null;
        List<Integer> nonCursed = new ArrayList<>();
        List<Integer> available = new ArrayList<>();
        for (int i = 0; i < sharedState.pool.size(); i++) {
            if (!sharedState.isAvailable(i)) continue;
            available.add(i);
            if (!sharedState.pool.get(i).isCursed()) {
                nonCursed.add(i);
            }
        }
        if (available.isEmpty()) return null;
        int slot =
                !nonCursed.isEmpty()
                        ? nonCursed.get(random.nextInt(nonCursed.size()))
                        : available.getFirst();
        return pickShared(picker, slot);
    }

    void beginBetweenDraft(Collection<UUID> players, RoundsStandings standings) {
        starterPhase = false;
        sharedState = null;
        Map<UUID, Map<LobbyThreat, Integer>> snapshots = new LinkedHashMap<>();
        for (UUID id : players) {
            if (id == null) continue;
            EnumMap<LobbyThreat, Integer> counts = new EnumMap<>(LobbyThreat.class);
            for (UUID other : players) {
                if (other == null || other.equals(id)) continue;
                PlayerDeck otherDeck = deck(other);
                for (LobbyThreat threat : LobbyThreat.values()) {
                    if (threat.matches(otherDeck)) {
                        counts.merge(threat, 1, Integer::sum);
                    }
                }
            }
            snapshots.put(id, Map.copyOf(counts));
        }

        for (UUID id : players) {
            if (id == null) continue;
            PlayerDeck deck = deck(id);
            boolean underdog = standings != null && standings.isUnderdog(id);
            boolean topHalf = standings != null && standings.isTopHalf(id);
            DraftState state = new DraftState(id);
            state.totalPicks = mode.betweenRoundPicks;
            state.picksRemaining = state.totalPicks;
            state.rerollsRemaining = 0;
            state.weaponOnlyCurrentPick = false;
            state.threatSnapshot = snapshots.getOrDefault(id, Map.of());
            state.offerCounterHints.clear();
            state.currentOffer =
                    rollOfferInternal(
                            deck,
                            false,
                            false,
                            underdog,
                            topHalf,
                            CHOICE_COUNT,
                            Set.of(),
                            state.threatSnapshot,
                            state.offerCounterHints);
            states.put(id, state);
        }
    }

    RoundsCard pick(UUID id, int choiceIndex, boolean underdog, boolean topHalf) {
        DraftState state = states.get(id);
        if (state == null || state.done()) return null;
        if (choiceIndex < 0 || choiceIndex >= state.currentOffer.size()) return null;

        RoundsCard chosen = state.currentOffer.get(choiceIndex);
        PlayerDeck deck = deck(id);
        deck.addCard(chosen);
        state.picksRemaining--;

        if (state.done()) {
            state.weaponOnlyCurrentPick = false;
            state.currentOffer = List.of();
            state.offerCounterHints.clear();
            return chosen;
        }

        state.weaponOnlyCurrentPick =
                starterPhase && state.currentPickNumber() <= mode.starterWeaponPicks;
        int offerCount =
                state.weaponOnlyCurrentPick ? RoundsBalance.STARTER_CHOICE_COUNT : CHOICE_COUNT;
        state.currentOffer =
                rollOfferInternal(
                        deck,
                        state.weaponOnlyCurrentPick,
                        starterPhase,
                        underdog,
                        topHalf,
                        offerCount,
                        Set.of(),
                        state.threatSnapshot,
                        state.offerCounterHints);
        return chosen;
    }

    boolean reroll(UUID id, boolean underdog, boolean topHalf) {
        return false;
    }

    Map<UUID, List<RoundsCard>> autoFinishAll(RoundsStandings standings) {
        Map<UUID, List<RoundsCard>> autoPicked = new LinkedHashMap<>();
        for (DraftState state : states.values()) {
            if (state.done()) continue;
            UUID id = state.playerId;
            boolean underdog = standings != null && standings.isUnderdog(id);
            boolean topHalf = standings != null && standings.isTopHalf(id);
            List<RoundsCard> pickedForPlayer = new ArrayList<>();
            while (!state.done() && !state.currentOffer.isEmpty()) {
                int index = pickSafeOfferIndex(state.currentOffer);
                RoundsCard chosen = pick(id, index, underdog, topHalf);
                if (chosen == null) break;
                pickedForPlayer.add(chosen);
            }
            if (!pickedForPlayer.isEmpty()) {
                autoPicked.put(id, List.copyOf(pickedForPlayer));
            }
        }
        return autoPicked;
    }

    boolean allDone(Collection<UUID> players) {
        for (UUID id : players) {
            DraftState state = states.get(id);
            if (state != null && !state.done()) {
                return false;
            }
        }
        return true;
    }

    boolean isEligible(
            PlayerDeck deck,
            RoundsCard card,
            boolean weaponOnly,
            boolean starter,
            boolean allowWeapons) {
        if (card == null || !card.activePool) return false;
        if (mode.duel && !card.duelAllowed) return false;
        if (starter && !card.starterAllowed) return false;
        if (deck.stacks(card) >= card.maxStacks) return false;

        if (weaponOnly) {
            if (!card.isWeapon()) return false;
        } else if (card.isWeapon()) {
            if (!allowWeapons || deck.weaponCount() >= RoundsBalance.MAX_WEAPONS) return false;
        }

        if (card.isActiveGadgetPerk()
                && deck.activeGadgetPerkCount() >= RoundsBalance.MAX_ACTIVE_PERK_GADGETS) {
            return false;
        }
        if (card.isCursed() && deck.cursedCount() >= RoundsBalance.MAX_CURSED_CARDS) {
            return false;
        }
        if (card.isCheatDeath() && deck.hasCheatDeath()) {
            return false;
        }

        if (card == RoundsCard.PHY_HEAVY_CURSE && deck.hasHeavyCurseIncompatible()) return false;
        if (card.isHeavyCurseIncompatible() && deck.has(RoundsCard.PHY_HEAVY_CURSE)) return false;

        if (card == RoundsCard.BLD_GLASS_CANNON
                && (deck.has(RoundsCard.PHY_GOLIATH) || deck.has(RoundsCard.PHY_TINY_BUG))) {
            return false;
        }
        if ((card == RoundsCard.PHY_GOLIATH || card == RoundsCard.PHY_TINY_BUG)
                && deck.has(RoundsCard.BLD_GLASS_CANNON)) {
            return false;
        }
        if (card == RoundsCard.PHY_GOLIATH && deck.has(RoundsCard.PHY_TINY_BUG)) return false;
        if (card == RoundsCard.PHY_TINY_BUG && deck.has(RoundsCard.PHY_GOLIATH)) return false;

        return switch (card) {
            case AIR_RECOIL_FLIGHT -> deck.supportsRecoilFlight();
            case PERK_ENDER_SHOT -> deck.supportsEnderShot();
            case PERK_WOOL_PIERCE -> deck.supportsWoolPierce();
            case PERK_BOARDING_MARK -> deck.hasPrimaryProjectileWeapon();
            case PERK_HYBRID_PULL ->
                    deck.hasPrimaryProjectileWeapon() || deck.has(RoundsCard.W_SPIDER_COCOON);
            case BLD_BERSERK_TEMPO, PERK_BLOOD_OFFERING -> deck.hasAccelerableCd();
            case POS_SHADOW_STEP, PERK_FLAME_DASH -> deck.hasMobilitySource();
            case EL_CATALYST -> deck.hasStatusSource();
            default -> true;
        };
    }

    private boolean anyCanDraftWeapon(List<UUID> order, RoundsCard weapon) {
        for (UUID id : order) {
            PlayerDeck deck = deck(id);
            if (!deck.has(weapon)
                    && !(weapon.isHeavyCurseIncompatible()
                            && deck.has(RoundsCard.PHY_HEAVY_CURSE))) {
                return true;
            }
        }
        return false;
    }

    private boolean isSharedPerkEligible(List<UUID> order, RoundsCard perk) {
        boolean anyStackSlot = false;
        boolean anyCursedSlot = !perk.isCursed();
        for (UUID id : order) {
            PlayerDeck deck = deck(id);
            if (deck.stacks(perk) < perk.maxStacks) {
                anyStackSlot = true;
            }
            if (perk.isCursed() && deck.cursedCount() < RoundsBalance.MAX_CURSED_CARDS) {
                anyCursedSlot = true;
            }
        }
        if (!anyStackSlot || !anyCursedSlot) return false;

        return switch (perk) {
            case PERK_WOOL_PIERCE -> anyDeckMatches(order, PlayerDeck::supportsWoolPierce);
            case PERK_ENDER_SHOT -> anyDeckMatches(order, PlayerDeck::supportsEnderShot);
            case AIR_RECOIL_FLIGHT -> anyDeckMatches(order, PlayerDeck::supportsRecoilFlight);
            case PERK_BOARDING_MARK ->
                    anyDeckMatches(order, PlayerDeck::hasPrimaryProjectileWeapon);
            case PERK_HYBRID_PULL ->
                    anyDeckMatches(
                            order,
                            d ->
                                    d.hasPrimaryProjectileWeapon()
                                            || d.has(RoundsCard.W_SPIDER_COCOON));
            case BLD_BERSERK_TEMPO, PERK_BLOOD_OFFERING ->
                    anyDeckMatches(order, PlayerDeck::hasAccelerableCd);
            case POS_SHADOW_STEP, PERK_FLAME_DASH ->
                    anyDeckMatches(order, PlayerDeck::hasMobilitySource);
            case EL_CATALYST -> anyDeckMatches(order, PlayerDeck::hasStatusSource);
            default -> true;
        };
    }

    private boolean anyDeckMatches(
            List<UUID> order, java.util.function.Predicate<PlayerDeck> predicate) {
        for (UUID id : order) {
            if (predicate.test(deck(id))) return true;
        }
        return false;
    }

    private RoundsCard pickSharedCard(List<UUID> order, List<RoundsCard> candidates) {
        if (candidates == null || candidates.isEmpty()) return null;
        EnumSet<CardRarity> unique = EnumSet.noneOf(CardRarity.class);
        for (RoundsCard card : candidates) {
            unique.add(card.rarity);
        }
        int totalWeight = 0;
        for (CardRarity rarity : unique) {
            int w = rarity.weight(true, mode.chaos, true);
            if (rarity == CardRarity.EPIC) w += 4;
            else if (rarity == CardRarity.LEGENDARY) w += 3;
            totalWeight += Math.max(0, w);
        }
        CardRarity chosenRarity = null;
        if (totalWeight <= 0) {
            List<CardRarity> list = List.copyOf(unique);
            chosenRarity = list.get(random.nextInt(list.size()));
        } else {
            int roll = random.nextInt(totalWeight);
            int acc = 0;
            for (CardRarity rarity : unique) {
                chosenRarity = rarity;
                int w = rarity.weight(true, mode.chaos, true);
                if (rarity == CardRarity.EPIC) w += 4;
                else if (rarity == CardRarity.LEGENDARY) w += 3;
                acc += Math.max(0, w);
                if (roll < acc) break;
            }
        }

        List<WeightedCard> tier = new ArrayList<>();
        double tierWeight = 0.0;
        for (RoundsCard card : candidates) {
            if (card.rarity != chosenRarity) continue;
            boolean anySynergy = false;
            for (UUID id : order) {
                if (hasDirectSynergy(deck(id), card)) {
                    anySynergy = true;
                    break;
                }
            }
            double w = anySynergy ? RoundsBalance.AFFINITY_BIAS : 1.0;
            tier.add(new WeightedCard(card, w));
            tierWeight += w;
        }
        if (tier.isEmpty()) return candidates.get(random.nextInt(candidates.size()));
        double roll = random.nextDouble() * tierWeight;
        double acc = 0.0;
        for (WeightedCard wc : tier) {
            acc += wc.weight();
            if (roll < acc) return wc.card();
        }
        return tier.getLast().card();
    }

    List<RoundsCard> rollOffer(
            PlayerDeck deck,
            boolean weaponOnly,
            boolean starter,
            boolean underdog,
            boolean topHalf,
            int count,
            Set<RoundsCard> avoid) {
        return rollOfferInternal(
                deck, weaponOnly, starter, underdog, topHalf, count, avoid, Map.of(), null);
    }

    private List<RoundsCard> rollOfferInternal(
            PlayerDeck deck,
            boolean weaponOnly,
            boolean starter,
            boolean underdog,
            boolean topHalf,
            int count,
            Set<RoundsCard> avoid,
            Map<LobbyThreat, Integer> threatSnapshot,
            Map<RoundsCard, String> outCounterHints) {
        if (outCounterHints != null) outCounterHints.clear();
        if (count <= 0) return List.of();
        Set<RoundsCard> avoidSet = avoid == null ? Set.of() : avoid;
        if (weaponOnly) {
            return rollStarterWeaponOffer(deck, starter, count, avoidSet);
        }
        return rollBetweenRoundOffer(
                deck, starter, underdog, topHalf, count, avoidSet, threatSnapshot, outCounterHints);
    }

    private List<RoundsCard> rollStarterWeaponOffer(
            PlayerDeck deck, boolean starter, int count, Set<RoundsCard> avoidSet) {
        List<RoundsCard> primary = new ArrayList<>();
        List<RoundsCard> fallback = new ArrayList<>();
        for (RoundsCard card : RoundsCard.activeValues()) {
            if (!isEligible(deck, card, true, starter, true)) continue;
            if (avoidSet.contains(card)) {
                fallback.add(card);
            } else {
                primary.add(card);
            }
        }

        if (primary.size() >= count && canSatisfyMeleeAndRanged(primary, count)) {
            return sampleUniformStarter(primary, count);
        }
        List<RoundsCard> combined = new ArrayList<>(primary);
        combined.addAll(fallback);
        if (combined.size() <= count) {
            Collections.shuffle(combined, random);
            return List.copyOf(combined);
        }
        return sampleUniformStarter(combined, count);
    }

    private List<RoundsCard> sampleUniformStarter(List<RoundsCard> pool, int count) {
        if (pool.size() <= count) {
            List<RoundsCard> copy = new ArrayList<>(pool);
            Collections.shuffle(copy, random);
            return List.copyOf(copy);
        }
        List<RoundsCard> scratch = new ArrayList<>(pool);
        for (int attempt = 0; attempt < 64; attempt++) {
            Collections.shuffle(scratch, random);
            List<RoundsCard> candidate = scratch.subList(0, count);
            if (count < 2 || hasDistinctMeleeAndRanged(candidate)) {
                return List.copyOf(candidate);
            }
        }

        // Constructive fallback if random sampling missed (e.g. heavily constrained pool).
        List<RoundsCard> meleeCandidates = new ArrayList<>();
        List<RoundsCard> rangedCandidates = new ArrayList<>();
        for (RoundsCard card : pool) {
            if (card.hasRole(CardCategory.MELEE)) meleeCandidates.add(card);
            if (card.hasRole(CardCategory.RANGED)) rangedCandidates.add(card);
        }
        Collections.shuffle(meleeCandidates, random);
        Collections.shuffle(rangedCandidates, random);
        List<RoundsCard> chosen = new ArrayList<>(count);
        for (RoundsCard m : meleeCandidates) {
            for (RoundsCard r : rangedCandidates) {
                if (m != r) {
                    chosen.add(m);
                    chosen.add(r);
                    break;
                }
            }
            if (!chosen.isEmpty()) break;
        }
        List<RoundsCard> rest = new ArrayList<>(pool);
        rest.removeAll(chosen);
        Collections.shuffle(rest, random);
        for (RoundsCard c : rest) {
            if (chosen.size() >= count) break;
            chosen.add(c);
        }
        Collections.shuffle(chosen, random);
        return List.copyOf(chosen);
    }

    private static boolean canSatisfyMeleeAndRanged(List<RoundsCard> pool, int count) {
        if (count < 2) return true;
        return hasDistinctMeleeAndRanged(pool);
    }

    private static boolean hasDistinctMeleeAndRanged(List<RoundsCard> cards) {
        for (int i = 0; i < cards.size(); i++) {
            if (!cards.get(i).hasRole(CardCategory.MELEE)) continue;
            for (int j = 0; j < cards.size(); j++) {
                if (i != j && cards.get(j).hasRole(CardCategory.RANGED)) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<RoundsCard> rollBetweenRoundOffer(
            PlayerDeck deck,
            boolean starter,
            boolean underdog,
            boolean topHalf,
            int count,
            Set<RoundsCard> avoidSet,
            Map<LobbyThreat, Integer> threatSnapshot,
            Map<RoundsCard, String> outCounterHints) {
        boolean luckBonus = deck.has(RoundsCard.META_GAMBLER_LUCK) && !topHalf;
        boolean allowWeapons = deck.weaponCount() < RoundsBalance.MAX_WEAPONS;

        List<RoundsCard> primaryPerks = new ArrayList<>();
        List<RoundsCard> fallbackPerks = new ArrayList<>();
        List<RoundsCard> primaryWeapons = new ArrayList<>();
        List<RoundsCard> fallbackWeapons = new ArrayList<>();

        for (RoundsCard card : RoundsCard.activeValues()) {
            if (!isEligible(deck, card, false, starter, allowWeapons)) continue;
            if (card.isWeapon()) {
                if (avoidSet.contains(card)) {
                    fallbackWeapons.add(card);
                } else {
                    primaryWeapons.add(card);
                }
            } else {
                if (avoidSet.contains(card)) {
                    fallbackPerks.add(card);
                } else {
                    primaryPerks.add(card);
                }
            }
        }

        List<RoundsCard> offer = new ArrayList<>(count);

        for (int slot = 0; slot < count; slot++) {
            RoundsCard picked = null;
            if (slot == 0) {
                picked =
                        pickSlot1Synergy(
                                deck, primaryPerks, fallbackPerks, offer, underdog, luckBonus);
            } else if (slot == 1) {
                picked =
                        pickSlot2Progression(
                                deck, primaryPerks, fallbackPerks, offer, underdog, luckBonus);
            } else if (slot == 2) {
                picked =
                        pickSlot3CounterOrNormal(
                                deck,
                                primaryPerks,
                                fallbackPerks,
                                avoidSet,
                                offer,
                                underdog,
                                luckBonus,
                                threatSnapshot,
                                outCounterHints);
            } else {
                picked =
                        pickSlot4Free(
                                deck,
                                primaryPerks,
                                fallbackPerks,
                                primaryWeapons,
                                fallbackWeapons,
                                offer,
                                underdog,
                                luckBonus);
            }

            if (picked == null) {
                List<RoundsCard> any =
                        remaining(
                                primaryPerks,
                                primaryWeapons,
                                fallbackPerks,
                                fallbackWeapons,
                                offer);
                picked = pickTierFirst(deck, any, underdog, luckBonus);
            }
            if (picked == null) break;
            offer.add(picked);
        }

        return List.copyOf(offer);
    }

    private RoundsCard pickSlot1Synergy(
            PlayerDeck deck,
            List<RoundsCard> primaryPerks,
            List<RoundsCard> fallbackPerks,
            List<RoundsCard> offer,
            boolean underdog,
            boolean luckBonus) {
        List<RoundsCard> primaryRemaining = remaining(primaryPerks, offer);
        List<RoundsCard> primarySynergy = new ArrayList<>();
        for (RoundsCard card : primaryRemaining) {
            if (hasDirectSynergy(deck, card)) primarySynergy.add(card);
        }
        if (!primarySynergy.isEmpty()) {
            return pickTierFirst(deck, primarySynergy, underdog, luckBonus);
        }
        if (!primaryRemaining.isEmpty()) {
            return pickTierFirst(deck, primaryRemaining, underdog, luckBonus);
        }
        List<RoundsCard> fallbackRemaining = remaining(fallbackPerks, offer);
        List<RoundsCard> fallbackSynergy = new ArrayList<>();
        for (RoundsCard card : fallbackRemaining) {
            if (hasDirectSynergy(deck, card)) fallbackSynergy.add(card);
        }
        return pickTierFirst(
                deck,
                fallbackSynergy.isEmpty() ? fallbackRemaining : fallbackSynergy,
                underdog,
                luckBonus);
    }

    private RoundsCard pickSlot2Progression(
            PlayerDeck deck,
            List<RoundsCard> primaryPerks,
            List<RoundsCard> fallbackPerks,
            List<RoundsCard> offer,
            boolean underdog,
            boolean luckBonus) {
        List<RoundsCard> pool = remaining(primaryPerks, offer);
        if (pool.isEmpty()) {
            pool = remaining(fallbackPerks, offer);
        }
        if (pool.isEmpty()) return null;
        if (!offer.isEmpty()) {
            CardCategory slot1Role = offer.getFirst().category;
            List<RoundsCard> distinctRole = new ArrayList<>();
            for (RoundsCard card : pool) {
                if (card.category != slot1Role) {
                    distinctRole.add(card);
                }
            }
            if (!distinctRole.isEmpty()) {
                pool = distinctRole;
            }
        }
        return pickTierFirst(deck, pool, underdog, luckBonus);
    }

    private RoundsCard pickSlot3CounterOrNormal(
            PlayerDeck deck,
            List<RoundsCard> primaryPerks,
            List<RoundsCard> fallbackPerks,
            Set<RoundsCard> avoidSet,
            List<RoundsCard> offer,
            boolean underdog,
            boolean luckBonus,
            Map<LobbyThreat, Integer> threatSnapshot,
            Map<RoundsCard, String> outCounterHints) {
        if (threatSnapshot != null && !threatSnapshot.isEmpty()) {
            boolean counterAlreadyInSlots12 = false;
            List<CounterOption> candidates = new ArrayList<>();
            for (var entry : threatSnapshot.entrySet()) {
                int votes = entry.getValue() == null ? 0 : entry.getValue();
                if (votes <= 0) continue;
                LobbyThreat threat = entry.getKey();
                RoundsCard counter = threat.counterCard;
                if (offer.contains(counter)) {
                    counterAlreadyInSlots12 = true;
                    break;
                }
                if (!avoidSet.contains(counter) && isEligible(deck, counter, false, false, false)) {
                    candidates.add(new CounterOption(threat, counter, votes));
                }
            }
            if (!counterAlreadyInSlots12
                    && !candidates.isEmpty()
                    && random.nextDouble() < COUNTERPICK_CHANCE) {
                CounterOption picked = pickCounterTierFirst(candidates, underdog, luckBonus);
                if (picked != null) {
                    if (outCounterHints != null) {
                        outCounterHints.put(picked.card(), picked.threat().hintKey);
                    }
                    return picked.card();
                }
            }
        }
        List<RoundsCard> pool = remaining(primaryPerks, offer);
        if (pool.isEmpty()) {
            pool = remaining(fallbackPerks, offer);
        }
        return pickTierFirst(deck, pool, underdog, luckBonus);
    }

    private RoundsCard pickSlot4Free(
            PlayerDeck deck,
            List<RoundsCard> primaryPerks,
            List<RoundsCard> fallbackPerks,
            List<RoundsCard> primaryWeapons,
            List<RoundsCard> fallbackWeapons,
            List<RoundsCard> offer,
            boolean underdog,
            boolean luckBonus) {
        List<RoundsCard> pool = new ArrayList<>();
        pool.addAll(remaining(primaryPerks, offer));
        pool.addAll(remaining(primaryWeapons, offer));
        if (pool.isEmpty()) {
            pool.addAll(remaining(fallbackPerks, offer));
            pool.addAll(remaining(fallbackWeapons, offer));
        }
        return pickTierFirst(deck, pool, underdog, luckBonus);
    }

    private CounterOption pickCounterTierFirst(
            List<CounterOption> candidates, boolean underdog, boolean luckBonus) {
        if (candidates.isEmpty()) return null;
        CardRarity chosenRarity =
                rollPresentRarity(
                        candidates.stream().map(c -> c.card().rarity).toList(),
                        underdog,
                        luckBonus);
        List<CounterOption> tier = new ArrayList<>();
        int totalVotes = 0;
        for (CounterOption opt : candidates) {
            if (opt.card().rarity == chosenRarity) {
                tier.add(opt);
                totalVotes += Math.max(1, opt.votes());
            }
        }
        if (tier.isEmpty()) return candidates.get(random.nextInt(candidates.size()));
        int roll = random.nextInt(totalVotes);
        int acc = 0;
        for (CounterOption opt : tier) {
            acc += Math.max(1, opt.votes());
            if (roll < acc) return opt;
        }
        return tier.getLast();
    }

    private RoundsCard pickTierFirst(
            PlayerDeck deck, List<RoundsCard> candidates, boolean underdog, boolean luckBonus) {
        if (candidates == null || candidates.isEmpty()) return null;
        List<CardRarity> present = new ArrayList<>(candidates.size());
        for (RoundsCard card : candidates) {
            present.add(card.rarity);
        }
        CardRarity chosenRarity = rollPresentRarity(present, underdog, luckBonus);

        List<WeightedCard> tier = new ArrayList<>();
        double totalWeight = 0.0;
        for (RoundsCard card : candidates) {
            if (card.rarity != chosenRarity) continue;
            double w = hasDirectSynergy(deck, card) ? RoundsBalance.AFFINITY_BIAS : 1.0;
            tier.add(new WeightedCard(card, w));
            totalWeight += w;
        }
        if (tier.isEmpty()) return candidates.get(random.nextInt(candidates.size()));
        if (totalWeight <= 0.0) return tier.get(random.nextInt(tier.size())).card();

        double roll = random.nextDouble() * totalWeight;
        double acc = 0.0;
        for (WeightedCard wc : tier) {
            acc += wc.weight();
            if (roll < acc) return wc.card();
        }
        return tier.getLast().card();
    }

    private CardRarity rollPresentRarity(
            Collection<CardRarity> presentRarities, boolean underdog, boolean luckBonus) {
        EnumSet<CardRarity> unique = EnumSet.noneOf(CardRarity.class);
        unique.addAll(presentRarities);
        int totalWeight = 0;
        for (CardRarity rarity : unique) {
            totalWeight += Math.max(0, rarity.weight(underdog, mode.chaos, luckBonus));
        }
        if (totalWeight <= 0) {
            List<CardRarity> list = List.copyOf(unique);
            return list.get(random.nextInt(list.size()));
        }
        int roll = random.nextInt(totalWeight);
        int acc = 0;
        CardRarity last = null;
        for (CardRarity rarity : unique) {
            last = rarity;
            acc += Math.max(0, rarity.weight(underdog, mode.chaos, luckBonus));
            if (roll < acc) return rarity;
        }
        return last;
    }

    static boolean hasDirectSynergy(PlayerDeck deck, RoundsCard candidate) {
        if (deck == null || candidate == null) return false;
        for (RoundsCard owned : deck.allCards()) {
            if (isComboPair(owned, candidate)) return true;
        }
        for (RoundsCard weapon : deck.weapons) {
            if (isWeaponPerkSynergy(weapon, candidate) || isWeaponPerkSynergy(candidate, weapon)) {
                return true;
            }
        }
        if ((candidate == RoundsCard.POS_SHADOW_STEP || candidate == RoundsCard.PERK_FLAME_DASH)
                && deck.hasMobilitySource()) {
            return true;
        }
        if (candidate == RoundsCard.EL_CATALYST && deck.hasStatusSource()) {
            return true;
        }
        if ((candidate == RoundsCard.BLD_BERSERK_TEMPO
                        || candidate == RoundsCard.PERK_BLOOD_OFFERING)
                && deck.hasAccelerableCd()) {
            return true;
        }
        return false;
    }

    private static boolean isComboPair(RoundsCard a, RoundsCard b) {
        return isPair(a, b, RoundsCard.AIR_UPPERCUT, RoundsCard.PERK_THUNDER_SPIKE)
                || isPair(a, b, RoundsCard.PHY_MULTISHOT, RoundsCard.POS_LONGSHOT)
                || isPair(a, b, RoundsCard.PHY_TINY_BUG, RoundsCard.PERK_WALL_JUMP)
                || isGroupPair(
                        a,
                        b,
                        Set.of(RoundsCard.W_HARPOON, RoundsCard.W_FROST_ORBS),
                        Set.of(RoundsCard.PERK_BOARDING_MARK, RoundsCard.PERK_HYBRID_PULL))
                || isGroupPair(
                        a,
                        b,
                        Set.of(RoundsCard.W_MACE_WIND, RoundsCard.W_TNT_SATCHEL),
                        Set.of(RoundsCard.AIR_METEOR, RoundsCard.PHY_MAGNET_PULL))
                || isGroupPair(
                        a,
                        b,
                        Set.of(RoundsCard.W_SPIDER_COCOON, RoundsCard.PHY_MINE_WOOL),
                        Set.of(RoundsCard.PERK_WOOL_RETURN))
                || isGroupPair(
                        a,
                        b,
                        Set.of(RoundsCard.W_FLAME_BOW, RoundsCard.W_RAIL_CROSSBOW),
                        Set.of(RoundsCard.PERK_WOOL_PIERCE, RoundsCard.PERK_ENDER_SHOT));
    }

    private static boolean isPair(RoundsCard a, RoundsCard b, RoundsCard x, RoundsCard y) {
        return (a == x && b == y) || (a == y && b == x);
    }

    private static boolean isGroupPair(
            RoundsCard a, RoundsCard b, Set<RoundsCard> left, Set<RoundsCard> right) {
        return (left.contains(a) && right.contains(b)) || (left.contains(b) && right.contains(a));
    }

    private static boolean isWeaponPerkSynergy(RoundsCard weapon, RoundsCard perk) {
        if (!weapon.isWeapon() || perk.isWeapon()) return false;
        return switch (perk) {
            case PHY_MULTISHOT -> weapon.supportsMultishot();
            case PHY_RICOCHET -> weapon.supportsRicochet();
            case POS_LONGSHOT -> weapon.supportsLongshot();
            case AIR_RECOIL_FLIGHT -> weapon.supportsRecoilFlight();
            case PERK_ENDER_SHOT -> weapon.supportsEnderShot();
            case PERK_WOOL_PIERCE -> weapon.supportsWoolPierce();
            case PERK_BOARDING_MARK -> weapon.isPrimaryProjectileWeapon();
            case PERK_HYBRID_PULL ->
                    weapon.isPrimaryProjectileWeapon() || weapon == RoundsCard.W_SPIDER_COCOON;
            default -> weapon.hasRole(perk.category);
        };
    }

    private static List<RoundsCard> remaining(List<RoundsCard> source, List<RoundsCard> excluded) {
        List<RoundsCard> out = new ArrayList<>(source.size());
        for (RoundsCard card : source) {
            if (!excluded.contains(card)) out.add(card);
        }
        return out;
    }

    private static List<RoundsCard> remaining(
            List<RoundsCard> a,
            List<RoundsCard> b,
            List<RoundsCard> c,
            List<RoundsCard> d,
            List<RoundsCard> excluded) {
        List<RoundsCard> out = new ArrayList<>();
        out.addAll(remaining(a, excluded));
        out.addAll(remaining(b, excluded));
        if (out.isEmpty()) {
            out.addAll(remaining(c, excluded));
            out.addAll(remaining(d, excluded));
        }
        return out;
    }

    private int pickSafeOfferIndex(List<RoundsCard> offer) {
        List<Integer> nonCursed = new ArrayList<>(offer.size());
        for (int i = 0; i < offer.size(); i++) {
            if (!offer.get(i).isCursed()) {
                nonCursed.add(i);
            }
        }
        if (!nonCursed.isEmpty()) {
            return nonCursed.get(random.nextInt(nonCursed.size()));
        }
        return random.nextInt(offer.size());
    }
}
