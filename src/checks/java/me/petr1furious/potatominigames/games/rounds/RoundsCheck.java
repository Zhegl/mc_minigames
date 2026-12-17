package me.petr1furious.potatominigames.games.rounds;

import me.petr1furious.potatominigames.i18n.I18n;

import org.bukkit.Location;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Pure JVM checks for ROUNDS v4 card catalog integrity, combat balance guardrails, 3-card starter
 * and N+1 shared draft rules, standings/pick-order logic, and per-round fighter state tracking.
 */
public final class RoundsCheck {
    private static final double EPS = 1e-9;

    public static void main(String[] args) {
        catalog();
        balanceGuardrails();
        draftEngine();
        standingsAndAntiSnowball();
        fighterState();
        textWrapping();
        System.out.println(
                "Rounds: 74-active/110-total catalog, v4 balance guardrails, shared draft engine,"
                        + " standings, fighter state and text wrapping passed");
    }

    private static void catalog() {
        RoundsCard[] cards = RoundsCard.values();
        check(cards.length == 110, "Catalog must contain exactly 110 cards, got " + cards.length);

        List<RoundsCard> activeCards = RoundsCard.activeValues();
        check(
                activeCards.size() == 74,
                "Active pool must contain 74 cards, got " + activeCards.size());

        int activeWeapons = 0;
        int activePerks = 0;
        int inactiveCount = 0;
        Map<CardRarity, Integer> activePerkRarities = new EnumMap<>(CardRarity.class);
        for (CardRarity r : CardRarity.values()) {
            activePerkRarities.put(r, 0);
        }

        Set<String> ids = new HashSet<>();
        for (RoundsCard card : cards) {
            check(ids.add(card.id()), "Duplicate card id: " + card.id());
            check(RoundsCard.byId(card.id()) == card, "byId roundtrip failed for " + card.id());
            check(
                    RoundsCard.byId(card.id().toUpperCase(Locale.ROOT)) == card,
                    "byId must be case-insensitive for " + card.id());
            check(!card.tags.isEmpty(), "Card must have non-empty tags: " + card.id());
            check(card.maxStacks >= 1, "Card maxStacks must be >= 1: " + card.id());
            check(card.icon != null, "Card icon must be non-null: " + card.id());
            check(card.rarity != null, "Card rarity must be non-null: " + card.id());
            check(card.category != null, "Card category must be non-null: " + card.id());
            check(
                    !card.roles.isEmpty()
                            && card.roles.size() <= 3
                            && card.roles.getFirst() == card.category,
                    "Card must have 1..3 roles starting with primary category: " + card.id());

            if (!card.activePool) {
                inactiveCount++;
                continue;
            }
            if (card.isWeapon()) {
                activeWeapons++;
                check(card.maxStacks == 1, "Active weapon maxStacks must be 1: " + card.id());
            } else {
                activePerks++;
                activePerkRarities.merge(card.rarity, 1, Integer::sum);
                if (card == RoundsCard.AIR_DOUBLE_JUMP) {
                    check(card.maxStacks == 2, "AIR_DOUBLE_JUMP must allow maxStacks == 2");
                } else {
                    check(
                            card.maxStacks == 1,
                            "All active perks except AIR_DOUBLE_JUMP must have maxStacks == 1: "
                                    + card.id());
                }
            }
        }

        check(RoundsCard.byId(null) == null, "byId(null) must return null");
        check(
                activeWeapons == 20 && activePerks == 54 && inactiveCount == 36,
                "Expected 20 active weapons, 54 active perks, 36 inactive legacy cards; got "
                        + activeWeapons
                        + "/"
                        + activePerks
                        + "/"
                        + inactiveCount);
        check(
                activePerkRarities.get(CardRarity.COMMON) == 13
                        && activePerkRarities.get(CardRarity.RARE) == 19
                        && activePerkRarities.get(CardRarity.EPIC) == 12
                        && activePerkRarities.get(CardRarity.LEGENDARY) == 7
                        && activePerkRarities.get(CardRarity.CURSED) == 3,
                "Expected 13 Common / 19 Rare / 12 Epic / 7 Legendary / 3 Cursed active perks, got "
                        + activePerkRarities);
        check(
                RoundsCard.W_SHOTGUN_CROSSBOW.activePool
                        && RoundsCard.W_SHOTGUN_CROSSBOW.isWeapon()
                        && RoundsCard.W_FANG_STAFF.activePool
                        && RoundsCard.W_FANG_STAFF.isWeapon(),
                "W_SHOTGUN_CROSSBOW and W_FANG_STAFF must be active weapons");

        check(
                RoundsCard.AIR_RECOIL_FLIGHT.rarity == CardRarity.RARE
                        && RoundsCard.AIR_RECOIL_FLIGHT.requiresProjectile,
                "AIR_RECOIL_FLIGHT must be RARE and require projectile weapon");
        check(!RoundsCard.META_PLAGIARISM.starterAllowed, "META_PLAGIARISM disallowed in starter");

        for (RoundsCard nonDuel :
                List.of(
                        RoundsCard.POS_FLANK_SPEED,
                        RoundsCard.EL_PLAGUE_SPREAD,
                        RoundsCard.META_VULTURE,
                        RoundsCard.BLD_MARTYR_BOMB,
                        RoundsCard.POS_TUNNEL_VISION)) {
            check(!nonDuel.duelAllowed, nonDuel.id() + " must not be allowed in Duel mode");
        }

        check(RoundsMutator.values().length == 7, "Expected 7 mutators");
        check(RoundsMode.values().length == 4, "Expected 4 modes");

        Locale ruLocale = Locale.forLanguageTag("ru");
        I18n.register();
        try {
            for (RoundsCard card : cards) {
                String nameKey = "rounds.card." + card.id() + ".name";
                String descKey = "rounds.card." + card.id() + ".desc";
                check(I18n.has(nameKey), "Missing i18n key: " + nameKey);
                check(I18n.has(descKey), "Missing i18n key: " + descKey);
                check(
                        !I18n.plain(I18n.tr(nameKey), Locale.ENGLISH).isBlank(),
                        "Blank EN name for " + card.id());
                check(
                        !I18n.plain(I18n.tr(nameKey), ruLocale).isBlank(),
                        "Blank RU name for " + card.id());
                check(
                        !I18n.plain(I18n.tr(descKey), Locale.ENGLISH).isBlank(),
                        "Blank EN desc for " + card.id());
                check(
                        !I18n.plain(I18n.tr(descKey), ruLocale).isBlank(),
                        "Blank RU desc for " + card.id());
            }
            for (RoundsDraftEngine.LobbyThreat threat : RoundsDraftEngine.LobbyThreat.values()) {
                check(I18n.has(threat.hintKey), "Missing counter hint i18n key: " + threat.hintKey);
                check(
                        !I18n.plain(I18n.tr(threat.hintKey), Locale.ENGLISH).isBlank(),
                        "Blank EN hint for " + threat.hintKey);
                check(
                        !I18n.plain(I18n.tr(threat.hintKey), ruLocale).isBlank(),
                        "Blank RU hint for " + threat.hintKey);
            }
            Map<String, Object[]> sharedDraftKeys = new LinkedHashMap<>();
            sharedDraftKeys.put("rounds.draft.title_weapon_3", new Object[0]);
            sharedDraftKeys.put("rounds.draft.queue_title", new Object[0]);
            sharedDraftKeys.put("rounds.draft.banner_shared_turn", new Object[0]);
            sharedDraftKeys.put("rounds.draft.banner_shared_wait", new Object[0]);
            sharedDraftKeys.put("rounds.draft.turn_yours", new Object[] {12});
            sharedDraftKeys.put("rounds.draft.claimed_by", new Object[] {"Steve"});
            sharedDraftKeys.put("rounds.draft.wait_turn_lore", new Object[] {"Steve"});
            sharedDraftKeys.put("rounds.draft.shared_start", new Object[] {5});
            sharedDraftKeys.put("rounds.draft.your_turn_bar", new Object[] {12});
            sharedDraftKeys.put("rounds.draft.turn_waiting", new Object[] {"Steve", 12});
            sharedDraftKeys.put("rounds.draft.queue_current", new Object[] {1, "Steve"});
            sharedDraftKeys.put("rounds.draft.queue_done", new Object[] {1, "Steve"});
            sharedDraftKeys.put("rounds.draft.queue_pending", new Object[] {2, "Alex"});
            sharedDraftKeys.put("rounds.draft.shared_picked", new Object[] {"Steve", "Katana"});
            sharedDraftKeys.put("rounds.draft.wait_turn_bar", new Object[] {"Steve", 12});
            sharedDraftKeys.put("rounds.bar.shared_draft", new Object[] {2, 3, "Steve", 12});
            for (var entry : sharedDraftKeys.entrySet()) {
                String sharedKey = entry.getKey();
                Object[] sampleArgs = entry.getValue();
                check(I18n.has(sharedKey), "Missing shared draft i18n key: " + sharedKey);
                check(
                        !I18n.plain(I18n.tr(sharedKey, sampleArgs), Locale.ENGLISH).isBlank(),
                        "Blank EN key: " + sharedKey);
                check(
                        !I18n.plain(I18n.tr(sharedKey, sampleArgs), ruLocale).isBlank(),
                        "Blank RU key: " + sharedKey);
            }
        } finally {
            I18n.unregister();
        }
    }

    private static void balanceGuardrails() {
        checkApprox(RoundsBalance.MAX_BURST_DAMAGE, 18.0, "MAX_BURST_DAMAGE must be 18.0");
        checkApprox(RoundsBalance.MAX_FLAT_BONUS, 9.0, "MAX_FLAT_BONUS must be 9.0");
        checkApprox(
                RoundsBalance.MAX_DAMAGE_MULTIPLIER, 2.50, "MAX_DAMAGE_MULTIPLIER must be 2.50");
        checkApprox(RoundsBalance.MAX_MAX_HP, 44.0, "MAX_MAX_HP must be 44.0");
        checkApprox(RoundsBalance.MIN_SCALE, 0.65, "MIN_SCALE must be 0.65");
        checkApprox(
                RoundsBalance.MAX_SATIATED_PER_WINDOW, 3.5, "MAX_SATIATED_PER_WINDOW must be 3.5");
        checkApprox(
                RoundsBalance.MAX_SUSTAIN_PER_WINDOW, 8.0, "MAX_SUSTAIN_PER_WINDOW must be 8.0");
        checkApprox(RoundsBalance.ANTI_HEAL_MULT, 0.40, "ANTI_HEAL_MULT must be 0.40");
        check(RoundsBalance.MAX_WEAPONS == 3, "MAX_WEAPONS must be 3");
        check(RoundsBalance.STARTER_CHOICE_COUNT == 3, "STARTER_CHOICE_COUNT must be 3");
        check(RoundsBalance.MAX_ACTIVE_PERK_GADGETS == 2, "MAX_ACTIVE_PERK_GADGETS must be 2");
        check(RoundsBalance.MAX_CURSED_CARDS == 1, "MAX_CURSED_CARDS must be 1");
        check(
                RoundsBalance.SHARED_DRAFT_TURN_SECONDS == 12L,
                "SHARED_DRAFT_TURN_SECONDS must be 12");
        checkApprox(RoundsBalance.SHIELD_MAX_STAMINA, 14.0, "SHIELD_MAX_STAMINA must be 14.0");

        checkApprox(
                RoundsBalance.computeHitDamage(10.0, 5.0, 20.0),
                34.0,
                "Hit damage must clamp mult to 2.50 and flat bonus to 9.0");
        checkApprox(
                RoundsBalance.computeHitDamage(10.0, 0.1, 0.0),
                4.0,
                "Hit damage must clamp min multiplier to 0.4");
        checkApprox(
                RoundsBalance.computeHitDamage(10.0, 1.0, -25.0),
                0.0,
                "Hit damage must never go negative");

        // Separate weaponBonus bypasses perk MAX_FLAT_BONUS=9.0 while perk flatBonus remains capped
        checkApprox(
                RoundsBalance.computeHitDamage(6.0, 1.0, RoundsBalance.maceSmashBonus(5.0), 0.0),
                12.0,
                "Mace smash 6.0 + 6.0 must not be clipped by MAX_FLAT_BONUS");
        checkApprox(
                RoundsBalance.computeHitDamage(6.5, 1.0, 3.0, 0.0),
                9.5,
                "Rail longshot 6.5 + 3.0 must not be clipped by MAX_FLAT_BONUS");
        checkApprox(
                RoundsBalance.computeHitDamage(6.0, 1.0, 5.0, 12.0),
                20.0,
                "Perk flatBonus caps at 9.0 while weaponBonus 5.0 remains intact");

        // 4-event burst check: Blood Axe active (+0.10) + Glass Cannon (+0.60) + Point Blank
        // (+0.40) -> mult 2.10, crit request 19.845 -> clamped to 18.0 burst cap
        Deque<RoundsBalance.TimedAmount> burstTurn = new ArrayDeque<>();
        double critReq =
                RoundsBalance.computeHitDamage(
                        7.0 * 1.5 * RoundsBalance.MELEE_CRIT_SCALE, 1.0 + 0.10 + 0.60 + 0.40, 0.0);
        checkApprox(critReq, 19.845, "Blood Axe v4 crit request");
        double e1Raw = RoundsBalance.applyBurstBudget(burstTurn, 0L, critReq);
        double e2Raw = RoundsBalance.applyBurstBudget(burstTurn, 650L, 4.8);
        double e3Raw = RoundsBalance.applyBurstBudget(burstTurn, 900L, critReq);
        double e4Raw = RoundsBalance.applyBurstBudget(burstTurn, 1_500L, 5.5);
        checkApprox(e1Raw, 18.0, "t=0ms clamped to MAX_BURST_DAMAGE 18.0");
        checkApprox(e2Raw, 4.8, "t=650ms afterimage unclipped after 500ms window");
        checkApprox(e3Raw, 13.2, "t=900ms clamped to 18.0 - 4.8 = 13.2");
        checkApprox(e4Raw, 5.5, "t=1500ms sticky bomb unclipped");

        // 500ms vs 501ms burst window boundary
        Deque<RoundsBalance.TimedAmount> burst = new ArrayDeque<>();
        checkApprox(RoundsBalance.applyBurstBudget(burst, 1_000L, 12.0), 12.0, "First burst hit");
        checkApprox(
                RoundsBalance.applyBurstBudget(burst, 1_200L, 10.0),
                6.0,
                "Second burst hit capped at remaining 6.0");
        checkApprox(
                RoundsBalance.applyBurstBudget(burst, 1_500L, 5.0),
                0.0,
                "Exact 500ms boundary still within window");
        checkApprox(
                RoundsBalance.applyBurstBudget(burst, 1_501L, 18.0),
                12.0,
                "At 501ms only the 1000ms entry expires, leaving 12.0 capacity");
        checkApprox(
                RoundsBalance.applyBurstBudget(burst, 2_002L, 18.0),
                18.0,
                "Burst budget resets cleanly after all entries age past 500ms");

        // Shared sustain (8.0/5s) + SATIATED sub-limit (3.5/5s)
        Deque<RoundsBalance.TimedAmount> satiated = new ArrayDeque<>();
        Deque<RoundsBalance.TimedAmount> sustain = new ArrayDeque<>();
        checkApprox(
                RoundsBalance.applySatiatedBudget(satiated, sustain, 10_000L, 2.0),
                2.0,
                "First satiated heal granted");
        checkApprox(
                RoundsBalance.applySatiatedBudget(satiated, sustain, 12_000L, 2.0),
                1.5,
                "Second satiated heal capped at 3.5 SATIATED limit");
        checkApprox(
                RoundsBalance.remainingSustainBudget(sustain, 12_000L),
                4.5,
                "4.5 card/absorption sustain must remain out of 8.0 after 3.5 SATIATED");
        checkApprox(
                RoundsBalance.applySustainBudget(sustain, 12_500L, 6.0),
                4.5,
                "Card heal uses remaining 4.5 sustain budget");
        checkApprox(
                RoundsBalance.applySatiatedBudget(satiated, sustain, 15_000L, 2.0),
                0.0,
                "Sustain cap holds at exact 5000ms boundary");
        checkApprox(
                RoundsBalance.applySatiatedBudget(satiated, sustain, 17_501L, 5.0),
                3.5,
                "Satiated resets to 3.5 after 5001ms");
        checkApprox(
                RoundsBalance.applySustainBudget(sustain, 17_501L, 5.0),
                4.5,
                "Shared sustain respects 3.5 already spent by satiated in the new window");

        // Effective max HP with Blood Pact (75%) and Glass Cannon (cap 12.0)
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(0.0, false, true),
                15.0,
                "Blood Pact reduces default 20.0 max HP to 75% (15.0)");
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(4.0, false, true),
                18.0,
                "Blood Pact applies 75% after bonus HP");
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(-12.0, false, true),
                10.0,
                "Blood Pact respects 10.0 min max HP floor");
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(20.0, true, false),
                12.0,
                "Glass Cannon hard-caps max HP at 12.0 even with +20 bonus HP");
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(-15.0, true, false),
                10.0,
                "Glass Cannon respects minimum max HP floor of 10.0");
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(0.0, false), 20.0, "Default max HP is 20.0");
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(30.0, false),
                44.0,
                "Non-Glass Cannon clamps high max HP to 44.0");

        checkApprox(RoundsBalance.clampScale(0.3), 0.65, "Scale min clamp");
        checkApprox(RoundsBalance.clampScale(1.1), 1.1, "Scale mid passthrough");
        checkApprox(RoundsBalance.clampScale(2.2), 1.40, "Scale max clamp");

        checkApprox(RoundsBalance.clampPassiveDr(-0.1), 0.0, "Passive DR min clamp");
        checkApprox(RoundsBalance.clampPassiveDr(0.25), 0.25, "Passive DR mid passthrough");
        checkApprox(RoundsBalance.clampPassiveDr(0.75), 0.50, "Passive DR max clamp");

        checkApprox(RoundsBalance.clampKnockback(0.05), 0.25, "Knockback min clamp");
        checkApprox(RoundsBalance.clampKnockback(1.25), 1.25, "Knockback mid passthrough");
        checkApprox(RoundsBalance.clampKnockback(3.0), 1.80, "Knockback max clamp");

        check(RoundsBalance.applyCooldown(10_000L, 0.80, false) == 4_500L, "CDR must cap at 55%");
        check(
                RoundsBalance.applyCooldown(10_000L, 0.20, false) == 8_000L,
                "20% CDR reduces 10s cooldown to 8s");
        check(
                RoundsBalance.applyCooldown(10_000L, 0.80, true) == 10_000L,
                "Protected cooldowns must ignore CDR completely");

        checkApprox(RoundsBalance.maceSmashBonus(1.49), 0.0, "Mace smash < 1.5 blocks is 0");
        checkApprox(RoundsBalance.maceSmashBonus(2.0), 1.5, "Mace smash at 2 blocks is 1.5");
        checkApprox(RoundsBalance.maceSmashBonus(10.0), 6.0, "Mace smash caps at 6.0");

        checkApprox(RoundsBalance.meteorDamage(2.49), 0.0, "Meteor slam < 2.5 blocks is 0");
        checkApprox(RoundsBalance.meteorDamage(2.5), 5.0, "Meteor slam at 2.5 blocks is 5.0");
        checkApprox(RoundsBalance.meteorDamage(15.0), 8.5, "Meteor slam caps at 8.5");
        checkApprox(
                RoundsBalance.AIRBORNE_MIN_HEIGHT, 0.60, "Airborne height threshold must be 0.60");
    }

    private static void draftEngine() {
        verifyModeProgression(RoundsMode.GROUP, 1, 2, 3);
        verifyModeProgression(RoundsMode.ENDURANCE, 1, 4, 5);
        verifyModeProgression(RoundsMode.DUEL, 1, 6, 7);
        verifyModeProgression(RoundsMode.CHAOS, 1, 4, 5);

        // Starter draft always offers 3 distinct active weapons with MELEE + RANGED via 2 distinct
        // items (W_HARPOON alone must never satisfy both), and 0 rerolls.
        UUID starterP = UUID.randomUUID();
        RoundsDraftEngine starterVerifyEngine =
                new RoundsDraftEngine(RoundsMode.ENDURANCE, new Random(77L));
        for (int i = 0; i < 200; i++) {
            starterVerifyEngine.beginStarterDraft(List.of(starterP));
            RoundsDraftEngine.DraftState ds = starterVerifyEngine.state(starterP);
            check(ds.rerollsRemaining == 0, "Starter draft must have 0 rerolls");
            check(!starterVerifyEngine.reroll(starterP, false, false), "reroll() must be false");
            List<RoundsCard> offer = ds.currentOffer;
            check(offer.size() == 3, "Starter draft must offer 3 weapons");
            check(Set.copyOf(offer).size() == 3, "Starter offers must be 3 distinct cards");
            boolean distinctPair = false;
            for (int a = 0; a < offer.size(); a++) {
                RoundsCard ca = offer.get(a);
                check(ca.activePool && ca.isWeapon(), "Starter card must be active weapon: " + ca);
                if (!ca.hasRole(CardCategory.MELEE)) continue;
                for (int b = 0; b < offer.size(); b++) {
                    if (a != b && offer.get(b).hasRole(CardCategory.RANGED)) {
                        distinctPair = true;
                    }
                }
            }
            check(
                    distinctPair,
                    "Starter draft must include MELEE and RANGED via 2 distinct weapons: " + offer);
        }

        // Sequential Shared-Pool N + 1 Draft (between rounds)
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        UUID p3 = UUID.randomUUID();
        UUID p4 = UUID.randomUUID();
        List<UUID> pickOrder = List.of(p4, p3, p2, p1);
        RoundsStandings standings = new RoundsStandings(pickOrder, RoundsMode.GROUP);
        standings.startRound(pickOrder);
        standings.recordElimination(p4);
        standings.recordElimination(p3);
        standings.recordElimination(p2);
        standings.finishRound(List.of(p1));

        RoundsDraftEngine sharedEngine = new RoundsDraftEngine(RoundsMode.GROUP, new Random(101L));
        for (UUID id : pickOrder) {
            sharedEngine.deck(id).addCard(RoundsCard.W_KATANA);
        }
        RoundsDraftEngine.SharedDraftState shared =
                sharedEngine.beginSharedBetweenDraft(pickOrder, standings);
        check(
                shared.pool.size() == pickOrder.size() + 1,
                "Shared pool must contain N + 1 cards (5), got " + shared.pool.size());
        check(
                Set.copyOf(shared.pool).size() == shared.pool.size(),
                "Shared pool cards must all be distinct");
        for (RoundsCard c : shared.pool) {
            check(c.activePool, "Shared pool must only contain active cards: " + c);
        }
        check(p4.equals(shared.currentPicker()), "1st eliminated must pick 1st");
        check(
                sharedEngine.pickShared(p1, 0) == null,
                "Non-current picker must not be allowed to pick");
        check(
                sharedEngine.pickShared(p4, -1) == null
                        && sharedEngine.pickShared(p4, shared.pool.size()) == null,
                "Out-of-bounds slot must return null");

        RoundsCard p4Pick = sharedEngine.pickShared(p4, 0);
        check(p4Pick != null, "Current picker p4 must succeed on slot 0");
        check(!shared.isAvailable(0), "Claimed slot 0 must become unavailable");
        check(
                sharedEngine.pickShared(p3, 0) == null,
                "Already claimed slot 0 must return null for p3");
        check(p3.equals(shared.currentPicker()), "2nd eliminated p3 must pick next");
        check(sharedEngine.pickShared(p3, 1) != null, "p3 pick slot 1 must succeed");
        check(p2.equals(shared.currentPicker()), "p2 must pick 3rd");
        check(sharedEngine.pickShared(p2, 2) != null, "p2 pick slot 2 must succeed");
        check(p1.equals(shared.currentPicker()), "Winner p1 must pick last");
        check(sharedEngine.pickShared(p1, 3) != null, "p1 pick slot 3 must succeed");
        check(shared.isDone() && shared.currentPicker() == null, "Shared draft must be done");
        check(shared.remainingCount() == 1, "Exactly 1 card must remain unclaimed after N picks");

        // Duel mode shared draft respects duelAllowed and pool size 3
        RoundsDraftEngine duelSharedEngine =
                new RoundsDraftEngine(RoundsMode.DUEL, new Random(202L));
        List<UUID> duelOrder = List.of(p2, p1);
        for (int seed = 0; seed < 25; seed++) {
            RoundsDraftEngine.SharedDraftState duelShared =
                    duelSharedEngine.beginSharedBetweenDraft(duelOrder, null);
            check(duelShared.pool.size() == 3, "Duel shared pool must have N + 1 = 3 cards");
            for (RoundsCard c : duelShared.pool) {
                check(c.duelAllowed && c.activePool, "Duel shared card must be duelAllowed: " + c);
            }
        }

        // autoPickCurrentShared() avoids CURSED cards whenever any non-cursed slot is available
        boolean sawCursedAndNonCursed = false;
        for (long seed = 0; seed < 300; seed++) {
            RoundsDraftEngine autoSharedEngine =
                    new RoundsDraftEngine(RoundsMode.CHAOS, new Random(seed));
            RoundsDraftEngine.SharedDraftState customShared =
                    autoSharedEngine.beginSharedBetweenDraft(List.of(p1, p2, p3, p4), null);
            boolean hasCursed = false;
            int nonCursedCount = 0;
            for (int i = 0; i < customShared.pool.size(); i++) {
                if (customShared.pool.get(i).isCursed()) {
                    hasCursed = true;
                } else {
                    nonCursedCount++;
                }
            }
            if (hasCursed && nonCursedCount >= 1) {
                sawCursedAndNonCursed = true;
                int claimed = 0;
                for (int i = 0; i < customShared.pool.size() && claimed < nonCursedCount - 1; i++) {
                    if (!customShared.pool.get(i).isCursed()) {
                        customShared.claimedBy.put(i, p1);
                        claimed++;
                    }
                }
                RoundsCard autoPicked = autoSharedEngine.autoPickCurrentShared();
                check(
                        autoPicked != null && !autoPicked.isCursed(),
                        "autoPickCurrentShared must avoid CURSED when any non-cursed option"
                                + " exists");
                break;
            }
        }
        check(
                sawCursedAndNonCursed,
                "Expected at least one shared pool with both cursed and non-cursed cards");

        // Max 3 weapons and no weapons offered once holding 3 weapons
        RoundsDraftEngine.PlayerDeck cappedWeaponsDeck = new RoundsDraftEngine.PlayerDeck();
        cappedWeaponsDeck.addCard(RoundsCard.W_KATANA);
        cappedWeaponsDeck.addCard(RoundsCard.W_FLAME_BOW);
        cappedWeaponsDeck.addCard(RoundsCard.W_AEGIS_SHIELD);
        cappedWeaponsDeck.addCard(RoundsCard.W_SHOTGUN_CROSSBOW);
        check(cappedWeaponsDeck.weaponCount() == 3, "PlayerDeck must enforce MAX_WEAPONS == 3");
        RoundsDraftEngine weaponCapEngine =
                new RoundsDraftEngine(RoundsMode.GROUP, new Random(303L));
        for (int i = 0; i < 200; i++) {
            List<RoundsCard> offer =
                    weaponCapEngine.rollOffer(
                            cappedWeaponsDeck, false, false, false, false, 4, Set.of());
            for (RoundsCard card : offer) {
                check(
                        !card.isWeapon(),
                        "No weapons may be offered once player holds MAX_WEAPONS (3)");
            }
        }

        RoundsDraftEngine betweenEngine = new RoundsDraftEngine(RoundsMode.GROUP, new Random(101L));

        // MAX_ACTIVE_PERK_GADGETS == 2
        RoundsDraftEngine.PlayerDeck gadgetDeck = new RoundsDraftEngine.PlayerDeck();
        gadgetDeck.addCard(RoundsCard.W_KATANA);
        gadgetDeck.addCard(RoundsCard.PHY_BOUNCE_PAD);
        gadgetDeck.addCard(RoundsCard.PHY_QUANTUM_SWAP);
        for (int i = 0; i < 200; i++) {
            for (RoundsCard card :
                    betweenEngine.rollOffer(gadgetDeck, false, false, false, false, 4, Set.of())) {
                check(
                        !card.isActiveGadgetPerk(),
                        "Active perk gadgets capped at 2, must not offer " + card);
            }
        }

        // MAX_CURSED_CARDS == 1
        RoundsDraftEngine.PlayerDeck cursedDeck = new RoundsDraftEngine.PlayerDeck();
        cursedDeck.addCard(RoundsCard.W_KATANA);
        cursedDeck.addCard(RoundsCard.BLD_BLOOD_PACT);
        for (int i = 0; i < 200; i++) {
            for (RoundsCard card :
                    betweenEngine.rollOffer(cursedDeck, false, false, false, false, 4, Set.of())) {
                check(!card.isCursed(), "Cursed cards capped at 1, must not offer " + card);
            }
        }

        // MAX_CHEAT_DEATH == 1 (mutual exclusion in both orders)
        RoundsDraftEngine.PlayerDeck lastBreathDeck = new RoundsDraftEngine.PlayerDeck();
        lastBreathDeck.addCard(RoundsCard.W_KATANA);
        lastBreathDeck.addCard(RoundsCard.BLD_LAST_BREATH);
        check(
                !betweenEngine.isEligible(
                        lastBreathDeck, RoundsCard.META_TIME_ANCHOR, false, false, false),
                "META_TIME_ANCHOR must be excluded when holding BLD_LAST_BREATH");
        RoundsDraftEngine.PlayerDeck anchorDeck = new RoundsDraftEngine.PlayerDeck();
        anchorDeck.addCard(RoundsCard.W_KATANA);
        anchorDeck.addCard(RoundsCard.META_TIME_ANCHOR);
        check(
                !betweenEngine.isEligible(
                        anchorDeck, RoundsCard.BLD_LAST_BREATH, false, false, false),
                "BLD_LAST_BREATH must be excluded when holding META_TIME_ANCHOR");

        // Symmetric exclusions: PHY_HEAVY_CURSE vs mobility cards in both orders
        RoundsDraftEngine.PlayerDeck heavyDeck = new RoundsDraftEngine.PlayerDeck();
        heavyDeck.addCard(RoundsCard.PHY_HEAVY_CURSE);
        for (RoundsCard mobility :
                List.of(
                        RoundsCard.W_MACE_WIND,
                        RoundsCard.W_GRAPPLE_HOOK,
                        RoundsCard.W_BLINK_DAGGER,
                        RoundsCard.AIR_DOUBLE_JUMP,
                        RoundsCard.AIR_GLIDE_DASH,
                        RoundsCard.AIR_RECOIL_FLIGHT,
                        RoundsCard.PHY_BOUNCE_PAD,
                        RoundsCard.PERK_WALL_JUMP,
                        RoundsCard.PERK_FLAME_DASH,
                        RoundsCard.PERK_ENDER_SHOT,
                        RoundsCard.PERK_WOOL_RETURN,
                        RoundsCard.PERK_BOARDING_MARK,
                        RoundsCard.BLD_ADRENALINE)) {
            check(
                    !betweenEngine.isEligible(heavyDeck, mobility, false, false, true),
                    "PHY_HEAVY_CURSE must exclude " + mobility);
            RoundsDraftEngine.PlayerDeck mobDeck = new RoundsDraftEngine.PlayerDeck();
            mobDeck.addCard(mobility);
            check(
                    !betweenEngine.isEligible(
                            mobDeck, RoundsCard.PHY_HEAVY_CURSE, false, false, false),
                    mobility + " must exclude PHY_HEAVY_CURSE");
        }

        // Symmetric exclusions: BLD_GLASS_CANNON <-> PHY_GOLIATH / PHY_TINY_BUG, and PHY_GOLIATH
        // <-> PHY_TINY_BUG
        verifyMutualExclusion(betweenEngine, RoundsCard.BLD_GLASS_CANNON, RoundsCard.PHY_GOLIATH);
        verifyMutualExclusion(betweenEngine, RoundsCard.BLD_GLASS_CANNON, RoundsCard.PHY_TINY_BUG);
        verifyMutualExclusion(betweenEngine, RoundsCard.PHY_GOLIATH, RoundsCard.PHY_TINY_BUG);

        // Capability gates: W_HARPOON alone never gets
        // RecoilFlight/EnderShot/WoolPierce (while Multishot/Ricochet have v4 melee modes)
        RoundsDraftEngine.PlayerDeck harpoonDeck = new RoundsDraftEngine.PlayerDeck();
        harpoonDeck.addCard(RoundsCard.W_HARPOON);
        RoundsDraftEngine gateEngine = new RoundsDraftEngine(RoundsMode.GROUP, new Random(404L));
        for (int i = 0; i < 250; i++) {
            List<RoundsCard> offer =
                    gateEngine.rollOffer(harpoonDeck, false, false, false, false, 4, Set.of());
            for (RoundsCard card : offer) {
                check(
                        card != RoundsCard.AIR_RECOIL_FLIGHT
                                && card != RoundsCard.PERK_ENDER_SHOT
                                && card != RoundsCard.PERK_WOOL_PIERCE,
                        "W_HARPOON-only deck must never be offered " + card);
            }
        }

        // PERK_WOOL_PIERCE only for Bow / Crossbow / Shotgun Crossbow (never Frost Orbs)
        RoundsDraftEngine.PlayerDeck frostDeck = new RoundsDraftEngine.PlayerDeck();
        frostDeck.addCard(RoundsCard.W_FROST_ORBS);
        check(
                !gateEngine.isEligible(frostDeck, RoundsCard.PERK_WOOL_PIERCE, false, false, false),
                "PERK_WOOL_PIERCE must not be eligible for W_FROST_ORBS");
        RoundsDraftEngine.PlayerDeck bowDeck = new RoundsDraftEngine.PlayerDeck();
        bowDeck.addCard(RoundsCard.W_FLAME_BOW);
        check(
                gateEngine.isEligible(bowDeck, RoundsCard.PERK_WOOL_PIERCE, false, false, false),
                "PERK_WOOL_PIERCE must be eligible for W_FLAME_BOW");
        RoundsDraftEngine.PlayerDeck railDeck = new RoundsDraftEngine.PlayerDeck();
        railDeck.addCard(RoundsCard.W_RAIL_CROSSBOW);
        check(
                gateEngine.isEligible(railDeck, RoundsCard.PERK_WOOL_PIERCE, false, false, false),
                "PERK_WOOL_PIERCE must be eligible for W_RAIL_CROSSBOW");
        RoundsDraftEngine.PlayerDeck shotgunDeck = new RoundsDraftEngine.PlayerDeck();
        shotgunDeck.addCard(RoundsCard.W_SHOTGUN_CROSSBOW);
        check(
                gateEngine.isEligible(
                        shotgunDeck, RoundsCard.PERK_WOOL_PIERCE, false, false, false),
                "PERK_WOOL_PIERCE must be eligible for W_SHOTGUN_CROSSBOW");

        // EL_CATALYST requires hasStatusSource; EL_PYRO_SKIN counts as a status source (fire aura)
        RoundsDraftEngine.PlayerDeck katanaOnlyDeck = new RoundsDraftEngine.PlayerDeck();
        katanaOnlyDeck.addCard(RoundsCard.W_KATANA);
        check(
                !gateEngine.isEligible(katanaOnlyDeck, RoundsCard.EL_CATALYST, false, false, false),
                "EL_CATALYST must not be eligible for W_KATANA alone");
        katanaOnlyDeck.addCard(RoundsCard.EL_IGNITE_CRIT);
        check(
                gateEngine.isEligible(katanaOnlyDeck, RoundsCard.EL_CATALYST, false, false, false),
                "EL_CATALYST must become eligible once a real status source is owned");

        // Counterpick snapshot: opponent with W_FLAME_BOW triggers EL_PYRO_SKIN with hint
        // rounds.counter.fire, never self-counters, and reroll() returns false
        UUID fireOpp = UUID.randomUUID();
        UUID defender = UUID.randomUUID();
        boolean sawCounterPick = false;
        for (int seed = 0; seed < 50; seed++) {
            RoundsDraftEngine counterEngine =
                    new RoundsDraftEngine(RoundsMode.ENDURANCE, new Random(seed));
            counterEngine.deck(fireOpp).addCard(RoundsCard.W_FLAME_BOW);
            counterEngine.deck(defender).addCard(RoundsCard.W_KATANA);
            counterEngine.beginBetweenDraft(List.of(fireOpp, defender), null);

            RoundsDraftEngine.DraftState fireOppState = counterEngine.state(fireOpp);
            check(
                    !fireOppState.threatSnapshot.containsKey(RoundsDraftEngine.LobbyThreat.FIRE),
                    "Counterpick snapshot must never self-counter own W_FLAME_BOW");

            RoundsDraftEngine.DraftState defState = counterEngine.state(defender);
            check(
                    defState.threatSnapshot.getOrDefault(RoundsDraftEngine.LobbyThreat.FIRE, 0)
                            == 1,
                    "Defender snapshot must detect 1 FIRE threat");
            if (defState.currentOffer.contains(RoundsCard.EL_PYRO_SKIN)
                    && "rounds.counter.fire"
                            .equals(defState.offerCounterHints.get(RoundsCard.EL_PYRO_SKIN))) {
                sawCounterPick = true;
                check(!counterEngine.reroll(defender, false, false), "Reroll is removed in v4");
                break;
            }
        }
        check(sawCounterPick, "Expected EL_PYRO_SKIN counterpick with rounds.counter.fire hint");

        // Duel mode exclusion for active cards and starter exclusion for META_PLAGIARISM
        RoundsDraftEngine duelEngine = new RoundsDraftEngine(RoundsMode.DUEL, new Random(505L));
        RoundsDraftEngine.PlayerDeck emptyDeck = new RoundsDraftEngine.PlayerDeck();
        for (int i = 0; i < 200; i++) {
            for (RoundsCard card :
                    duelEngine.rollOffer(emptyDeck, false, i % 2 == 0, false, false, 4, Set.of())) {
                check(
                        card.duelAllowed && card.activePool,
                        "DUEL must only offer active duelAllowed");
            }
        }
        RoundsDraftEngine starterEngine = new RoundsDraftEngine(RoundsMode.GROUP, new Random(606L));
        for (int i = 0; i < 200; i++) {
            for (RoundsCard card :
                    starterEngine.rollOffer(emptyDeck, false, true, false, false, 4, Set.of())) {
                check(
                        card != RoundsCard.META_PLAGIARISM && card.starterAllowed,
                        "Starter draft must never offer META_PLAGIARISM");
            }
        }

        // Timeout autoFinishAll never picks CURSED when any non-cursed option exists (50 seeds)
        for (long seed = 0; seed < 50; seed++) {
            UUID tPlayer = UUID.randomUUID();
            RoundsDraftEngine timeoutEngine =
                    new RoundsDraftEngine(RoundsMode.GROUP, new Random(seed));
            timeoutEngine.beginStarterDraft(List.of(tPlayer));
            RoundsDraftEngine.DraftState state = timeoutEngine.state(tPlayer);
            state.picksRemaining = 1;
            state.weaponOnlyCurrentPick = false;
            state.currentOffer =
                    List.of(
                            RoundsCard.PHY_HEAVY_CURSE,
                            RoundsCard.BLD_BLOOD_PACT,
                            RoundsCard.AIR_DOUBLE_JUMP);
            Map<UUID, List<RoundsCard>> picked = timeoutEngine.autoFinishAll(null);
            List<RoundsCard> playerPicked = picked.get(tPlayer);
            check(
                    playerPicked != null
                            && playerPicked.size() == 1
                            && playerPicked.getFirst() == RoundsCard.AIR_DOUBLE_JUMP,
                    "autoFinishAll must avoid CURSED cards whenever a non-cursed option exists");
        }
    }

    private static void verifyMutualExclusion(
            RoundsDraftEngine engine, RoundsCard first, RoundsCard second) {
        RoundsDraftEngine.PlayerDeck deckA = new RoundsDraftEngine.PlayerDeck();
        deckA.addCard(first);
        check(
                !engine.isEligible(deckA, second, false, false, false),
                first + " must exclude " + second);
        RoundsDraftEngine.PlayerDeck deckB = new RoundsDraftEngine.PlayerDeck();
        deckB.addCard(second);
        check(
                !engine.isEligible(deckB, first, false, false, false),
                second + " must exclude " + first);
    }

    private static void verifyModeProgression(
            RoundsMode mode,
            int expectedStarterPicks,
            int betweenRoundsCount,
            int expectedTotalCards) {
        UUID player = UUID.randomUUID();
        List<UUID> roster = List.of(player);
        RoundsDraftEngine engine = new RoundsDraftEngine(mode, new Random(mode.ordinal() + 17L));

        engine.beginStarterDraft(roster);
        RoundsDraftEngine.DraftState state = engine.state(player);
        check(
                state.totalPicks == expectedStarterPicks
                        && state.picksRemaining == expectedStarterPicks,
                mode.id + " starter picks mismatch");
        check(state.weaponOnlyCurrentPick, mode.id + " first starter pick must be weapon-only");
        check(state.currentOffer.size() == 3, mode.id + " starter draft must offer 3 weapons");
        for (RoundsCard card : state.currentOffer) {
            check(card.isWeapon(), mode.id + " starter pick 1 must offer strictly weapons");
        }

        for (int pickIdx = 0; pickIdx < expectedStarterPicks; pickIdx++) {
            check(engine.pick(player, 0, false, false) != null, "Starter pick must succeed");
        }
        check(state.done(), "Starter draft must complete after all starter picks");
        check(
                engine.deck(player).totalCardCount() == expectedStarterPicks,
                mode.id + " deck size after starter draft");

        for (int round = 0; round < betweenRoundsCount; round++) {
            RoundsDraftEngine.SharedDraftState shared =
                    engine.beginSharedBetweenDraft(roster, null);
            check(shared.pool.size() == 2, mode.id + " 1-player shared pool must be N + 1 = 2");
            check(engine.pickShared(player, 0) != null, "Shared between pick must succeed");
            check(shared.isDone(), "Shared draft must finish after all players pick");
        }
        check(
                engine.deck(player).totalCardCount() == expectedTotalCards,
                mode.id + " total cards mismatch: expected " + expectedTotalCards);
    }

    private static void standingsAndAntiSnowball() {
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();
        UUID p3 = UUID.randomUUID();
        UUID p4 = UUID.randomUUID();
        List<UUID> players = List.of(p1, p2, p3, p4);

        RoundsStandings ffa = new RoundsStandings(players, RoundsMode.GROUP);
        ffa.startRound(players);
        check(ffa.bountyLeader() == null, "Bounty leader must be null in Round 1");

        check(!ffa.recordKill(p1, p3), "No bounty in Round 1");
        ffa.recordElimination(p3);
        check(!ffa.recordKill(p1, p4), "No bounty in Round 1");
        ffa.recordElimination(p4);
        check(ffa.points(p1) == 1, "2 kills in a round must award +1 kill point");
        ffa.recordElimination(p2);

        Map<UUID, Integer> awarded = ffa.finishRound(List.of(p1));
        check(awarded.get(p1) == 3, "1st place must award +3");
        check(awarded.get(p2) == 2, "2nd place must award +2");
        check(awarded.get(p4) == 1, "3rd place must award +1");
        check(awarded.get(p3) == 0, "4th place must award 0");
        check(
                ffa.points(p1) == 4
                        && ffa.points(p2) == 2
                        && ffa.points(p4) == 1
                        && ffa.points(p3) == 0,
                "FFA Round 1 cumulative points mismatch");

        // Underdog detection: bottom half returns true, top returns false
        check(ffa.isUnderdog(p3) && ffa.isUnderdog(p4), "Bottom half must be underdogs");
        check(!ffa.isUnderdog(p1) && !ffa.isUnderdog(p2), "Top half must not be underdogs");

        // Round 2 bounty leader and claim
        ffa.startRound(players);
        check(p1.equals(ffa.bountyLeader()), "p1 must become bounty leader in Round 2");
        int p3BeforeBounty = ffa.points(p3);
        check(ffa.recordKill(p3, p1), "Killing bounty leader must return true");
        check(ffa.points(p3) == p3BeforeBounty + 1, "Killing bounty leader grants +1 bounty point");

        // Verify per-round kill point cap (+1 at 2 kills, +2 at 4 kills, capped at +2 at 6 kills)
        UUID k = UUID.randomUUID();
        UUID v = UUID.randomUUID();
        RoundsStandings killCap = new RoundsStandings(List.of(k, v), RoundsMode.GROUP);
        killCap.startRound(List.of(k, v));
        killCap.recordKill(k, v);
        killCap.recordKill(k, v);
        check(killCap.points(k) == 1, "2 kills award +1 kill point");
        killCap.recordKill(k, v);
        killCap.recordKill(k, v);
        check(killCap.points(k) == 2, "4 kills award +2 kill points");
        killCap.recordKill(k, v);
        killCap.recordKill(k, v);
        check(killCap.points(k) == 2, "6 kills remain capped at +2 kill points per round");

        check(!ffa.matchComplete(), "Group continues after two rounds");
        ffa.startRound(players);
        ffa.finishRound(List.of(p1));
        check(ffa.matchComplete(), "Group still ends after three rounds");

        // Duel points come only from outright round wins.
        UUID d1 = UUID.randomUUID();
        UUID d2 = UUID.randomUUID();
        List<UUID> duelPlayers = List.of(d1, d2);
        RoundsStandings duel = new RoundsStandings(duelPlayers, RoundsMode.DUEL);
        duel.startRound(duelPlayers);
        check(duel.bountyLeader() == null, "Duel bounty leader must be null in Round 1");
        check(!duel.recordKill(d1, d2), "Duel kill returns false for bounty");
        check(!duel.recordKill(d1, d2), "Duel kill returns false for bounty");
        check(duel.points(d1) == 0, "Kill points must be disabled in Duel mode");
        duel.recordElimination(d2);
        duel.finishRound(List.of(d1));
        check(duel.points(d1) == 1 && duel.points(d2) == 0 && !duel.matchComplete(), "1-0");
        duel.addBonusPoint(d2, 1);
        check(duel.points(d2) == 0, "No bonus duel points");

        duel.startRound(duelPlayers);
        check(duel.bountyLeader() == null, "Duel bounty leader must remain null in Round 2+");
        duel.recordElimination(d2);
        duel.finishRound(List.of(d1));
        check(duel.points(d1) == 2 && !duel.matchComplete(), "Continue at 2-0");
        for (int i = 1; i <= 2; i++) {
            duel.startRound(duelPlayers);
            duel.finishRound(List.of(d2));
            check(duel.points(d2) == i && !duel.matchComplete(), "Continue through 2-2");
        }
        duel.startRound(duelPlayers);
        duel.finishRound(duelPlayers);
        duel.startRound(duelPlayers);
        duel.recordElimination(d1);
        duel.recordElimination(d2);
        duel.finishRound(List.of());
        check(
                duel.points(d1) == 2 && duel.points(d2) == 2 && !duel.matchComplete(),
                "Timeout and double elimination give no points even after round five");
        duel.startRound(duelPlayers);
        duel.finishRound(List.of(d2));
        check(
                duel.points(d2) == 3 && duel.matchComplete() && duel.ranked().getFirst().equals(d2),
                "Comeback wins 3-2");
        RoundsStandings sweep = new RoundsStandings(duelPlayers, RoundsMode.DUEL);
        for (int i = 1; i <= 3; i++) {
            sweep.startRound(duelPlayers);
            sweep.finishRound(List.of(d1));
            check(sweep.matchComplete() == (i == 3), "End a sweep on the third point");
        }

        // draftPickOrder: 1st eliminated picks 1st, 2nd eliminated picks 2nd, winner picks last
        RoundsStandings pickOrderStd = new RoundsStandings(players, RoundsMode.GROUP);
        pickOrderStd.startRound(players);
        pickOrderStd.recordElimination(p3);
        pickOrderStd.recordElimination(p2);
        pickOrderStd.recordElimination(p4);
        pickOrderStd.finishRound(List.of(p1));
        check(
                pickOrderStd
                        .draftPickOrder(players, Map.of(p1, 12.0))
                        .equals(List.of(p3, p2, p4, p1)),
                "draftPickOrder must order 1st dead -> 2nd dead -> 3rd dead -> winner");

        // Draw survivors: lowest HP picks earlier, ties broken by lowest points then roster order
        RoundsStandings drawOrder = new RoundsStandings(players, RoundsMode.GROUP);
        drawOrder.startRound(players);
        drawOrder.recordElimination(p4);
        drawOrder.finishRound(List.of(p1, p2, p3));
        // p1, p2, p3 all have 3 pts; sort by survivor HP: p2 (5.0) < p3 (14.0) < p1 (18.0)
        List<UUID> drawPick =
                drawOrder.draftPickOrder(players, Map.of(p1, 18.0, p2, 5.0, p3, 14.0));
        check(
                drawPick.equals(List.of(p4, p2, p3, p1)),
                "Draw survivors must be ordered after eliminated by lowest HP, got " + drawPick);
        // Equal HP tie-break by lowest match points
        drawOrder.startRound(players);
        drawOrder.recordKill(p1, p4);
        drawOrder.recordKill(p1, p4); // p1 now has +1 kill pt (4 pts vs p2's 3 pts)
        drawOrder.recordElimination(p4);
        drawOrder.finishRound(List.of(p1, p2, p3));
        List<UUID> hpTiedPick =
                drawOrder.draftPickOrder(players, Map.of(p1, 10.0, p2, 10.0, p3, 10.0));
        check(
                hpTiedPick.equals(List.of(p4, p2, p3, p1)),
                "Equal-HP draw survivors must break ties by lowest points then roster order, got "
                        + hpTiedPick);
    }

    private static void fighterState() {
        RoundsFighterState state = new RoundsFighterState(UUID.randomUUID());
        state.setCooldown(RoundsCard.AIR_METEOR, 1_000L, 10_000L, 0.0, false);
        state.setCooldown(RoundsCard.POS_SHIFT_PARRY, 1_000L, 8_500L, 0.0, true);
        state.setCooldown(RoundsCard.META_TIME_ANCHOR, 1_000L, 18_000L, 0.0, true);
        state.setCooldown(RoundsCard.PHY_QUANTUM_SWAP, 1_000L, 12_000L, 0.0, true);

        state.reduceNonProtectedCooldowns(3_000L);
        check(
                state.remainingMs(RoundsCard.AIR_METEOR, 1_000L) == 7_000L,
                "Normal cooldown must be reduced by 3000ms");
        check(
                state.remainingMs(RoundsCard.POS_SHIFT_PARRY, 1_000L) == 8_500L,
                "POS_SHIFT_PARRY protected cooldown must not be reduced");
        check(
                state.remainingMs(RoundsCard.META_TIME_ANCHOR, 1_000L) == 18_000L,
                "META_TIME_ANCHOR protected cooldown must not be reduced");
        check(
                state.remainingMs(RoundsCard.PHY_QUANTUM_SWAP, 1_000L) == 12_000L,
                "PHY_QUANTUM_SWAP protected cooldown must not be reduced");

        // Control (4s) and Darkness (6s) immunity windows
        check(state.canControl(1_000L), "Control initially available");
        state.markControlled(1_000L);
        check(!state.canControl(4_999L), "Control immunity must hold for 4000ms");
        check(state.canControl(5_000L), "Control immunity expires at 4000ms");

        check(state.canDarken(1_000L), "Darkness initially available");
        state.markDarkened(1_000L);
        check(!state.canDarken(6_999L), "Darkness immunity must hold for 6000ms");
        check(state.canDarken(7_000L), "Darkness immunity expires at 6000ms");

        // Unified non-stacking anti-heal (4s)
        check(!state.hasAntiHeal(1_000L), "Anti-heal initially inactive");
        state.applyAntiHeal(1_000L);
        check(state.hasAntiHeal(4_999L), "Anti-heal lasts 4000ms");
        check(!state.hasAntiHeal(5_000L), "Anti-heal expires at 4000ms");

        // healthLostInLast over 3.5s window
        Location pos = new Location(null, 0.5, 80.0, 0.5);
        state.recordHistory(1_000L, pos, 20.0);
        state.recordHistory(2_000L, pos, 18.0);
        state.recordHistory(3_500L, pos, 14.5);
        checkApprox(
                state.healthLostInLast(5_000L, 3_500L, 12.5),
                5.5,
                "healthLostInLast must ignore points outside 3.5s window and return 18.0 - 12.5");
        checkApprox(
                state.healthLostInLast(5_000L, 3_500L, 20.0),
                0.0,
                "healthLostInLast must clamp to 0.0 when current HP exceeds window peak");

        // invulnerableNoAttack 800ms window
        state.invulnNoAttackUntilMs = 10_800L;
        check(state.invulnerableNoAttack(10_000L), "Invulnerable at start of 800ms window");
        check(state.invulnerableNoAttack(10_799L), "Invulnerable just before 800ms ends");
        check(!state.invulnerableNoAttack(10_800L), "Invulnerability expires at 800ms");
    }

    private static void textWrapping() {
        check(RoundsText.wrapPlain("", 36).isEmpty(), "Empty text must wrap to empty list");
        List<String> wrapped =
                RoundsText.wrapPlain(
                        "[Right-Click] Aim at block for a 2.5s vortex that pulls enemies in, then"
                                + " blasts 3.5 dmg (11s CD)",
                        36);
        check(wrapped.size() >= 2, "Long description must wrap across multiple lines");
        for (String line : wrapped) {
            check(line.length() <= 36, "Wrapped line exceeded 36 chars: " + line);
        }
    }

    private static void checkApprox(double actual, double expected, String message) {
        if (Math.abs(actual - expected) > EPS) {
            throw new AssertionError(message + " (expected " + expected + ", got " + actual + ")");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
