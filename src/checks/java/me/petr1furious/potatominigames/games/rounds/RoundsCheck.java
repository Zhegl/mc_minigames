package me.petr1furious.potatominigames.games.rounds;

import me.petr1furious.potatominigames.i18n.I18n;

import org.bukkit.Location;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Pure JVM checks for ROUNDS v3 card catalog integrity, combat balance guardrails, draft engine
 * rules, standings/bounty anti-snowball logic, and per-round fighter state tracking.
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
                "Rounds: 63-active/108-total catalog, v3 balance guardrails, draft engine,"
                        + " standings, fighter state and text wrapping passed");
    }

    private static void catalog() {
        RoundsCard[] cards = RoundsCard.values();
        check(cards.length == 108, "Catalog must contain exactly 108 cards, got " + cards.length);

        List<RoundsCard> activeCards = RoundsCard.activeValues();
        check(
                activeCards.size() == 63,
                "Active pool must contain 63 cards, got " + activeCards.size());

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
                activeWeapons == 13 && activePerks == 50 && inactiveCount == 45,
                "Expected 13 active weapons, 50 active perks, 45 inactive legacy cards; got "
                        + activeWeapons
                        + "/"
                        + activePerks
                        + "/"
                        + inactiveCount);
        check(
                activePerkRarities.get(CardRarity.COMMON) == 13
                        && activePerkRarities.get(CardRarity.RARE) == 18
                        && activePerkRarities.get(CardRarity.EPIC) == 11
                        && activePerkRarities.get(CardRarity.LEGENDARY) == 5
                        && activePerkRarities.get(CardRarity.CURSED) == 3,
                "Expected 13 Common / 18 Rare / 11 Epic / 5 Legendary / 3 Cursed active perks, got "
                        + activePerkRarities);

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
        } finally {
            I18n.unregister();
        }
    }

    private static void balanceGuardrails() {
        checkApprox(RoundsBalance.MAX_BURST_DAMAGE, 12.0, "MAX_BURST_DAMAGE must be 12.0");
        checkApprox(RoundsBalance.MAX_FLAT_BONUS, 4.5, "MAX_FLAT_BONUS must be 4.5");
        checkApprox(
                RoundsBalance.MAX_DAMAGE_MULTIPLIER, 1.65, "MAX_DAMAGE_MULTIPLIER must be 1.65");
        check(RoundsBalance.MAX_WEAPONS == 2, "MAX_WEAPONS must be 2");
        check(RoundsBalance.MAX_ACTIVE_PERK_GADGETS == 2, "MAX_ACTIVE_PERK_GADGETS must be 2");
        check(RoundsBalance.MAX_CURSED_CARDS == 1, "MAX_CURSED_CARDS must be 1");
        checkApprox(
                RoundsBalance.MAX_SATIATED_PER_WINDOW, 3.0, "MAX_SATIATED_PER_WINDOW must be 3.0");
        checkApprox(
                RoundsBalance.MAX_SUSTAIN_PER_WINDOW, 6.0, "MAX_SUSTAIN_PER_WINDOW must be 6.0");

        checkApprox(
                RoundsBalance.computeHitDamage(10.0, 5.0, 20.0),
                21.0,
                "Hit damage must clamp mult to 1.65 and flat bonus to 4.5");
        checkApprox(
                RoundsBalance.computeHitDamage(10.0, 0.1, 0.0),
                4.0,
                "Hit damage must clamp min multiplier to 0.4");
        checkApprox(
                RoundsBalance.computeHitDamage(10.0, 1.0, -25.0),
                0.0,
                "Hit damage must never go negative");

        // Separate weaponBonus bypasses perk MAX_FLAT_BONUS=4.5 while perk flatBonus remains capped
        checkApprox(
                RoundsBalance.computeHitDamage(6.0, 1.0, RoundsBalance.maceSmashBonus(5.0), 0.0),
                11.0,
                "Mace smash 6.0 + 5.0 must not be clipped by MAX_FLAT_BONUS");
        checkApprox(
                RoundsBalance.computeHitDamage(6.5, 1.0, 2.5, 0.0),
                9.0,
                "Rail longshot 6.5 + 2.5 must not be clipped by MAX_FLAT_BONUS");
        checkApprox(
                RoundsBalance.computeHitDamage(6.0, 1.0, 5.0, 10.0),
                15.5,
                "Perk flatBonus caps at 4.5 while weaponBonus 5.0 remains intact");

        // TURN 8 4-event burst check: Blood Axe active (+0.10) + Glass Cannon (+0.30) + Point Blank
        // (+0.15)
        // t=0ms crit 13.5625 -> 12.0 -> 8.640; t=650ms afterimage 3.85 -> 2.144;
        // t=900ms crit 13.5625 -> remaining 8.15 -> 5.240; t=1500ms sticky bomb 3.0 -> 1.620
        Deque<RoundsBalance.TimedAmount> burstTurn8 = new ArrayDeque<>();
        double critReq = RoundsBalance.computeHitDamage(7.0 * 1.25, 1.0 + 0.10 + 0.30 + 0.15, 0.0);
        checkApprox(critReq, 13.5625, "TURN 8 Blood Axe crit request");
        double e1Raw = RoundsBalance.applyBurstBudget(burstTurn8, 0L, critReq);
        double e2Raw = RoundsBalance.applyBurstBudget(burstTurn8, 650L, 3.85);
        double e3Raw = RoundsBalance.applyBurstBudget(burstTurn8, 900L, critReq);
        double e4Raw = RoundsBalance.applyBurstBudget(burstTurn8, 1_500L, 3.0);
        checkApprox(e1Raw, 12.0, "TURN 8 t=0ms clamped to 12.0");
        checkApprox(e2Raw, 3.85, "TURN 8 t=650ms afterimage unclipped");
        checkApprox(e3Raw, 8.15, "TURN 8 t=900ms clamped to 12.0 - 3.85 = 8.15");
        checkApprox(e4Raw, 3.0, "TURN 8 t=1500ms sticky bomb unclipped");
        double totalAfterArmor =
                RoundsBalance.armorAfter13(e1Raw)
                        + RoundsBalance.armorAfter13(e2Raw)
                        + RoundsBalance.armorAfter13(e3Raw)
                        + RoundsBalance.armorAfter13(e4Raw);
        check(
                Math.abs(totalAfterArmor - 17.6449) < 0.01 && totalAfterArmor < 20.0,
                "TURN 8 4-event burst after 13 armor must be ~17.645 HP < 20.0, got "
                        + totalAfterArmor);

        // 500ms vs 501ms burst window boundary
        Deque<RoundsBalance.TimedAmount> burst = new ArrayDeque<>();
        checkApprox(RoundsBalance.applyBurstBudget(burst, 1_000L, 8.0), 8.0, "First burst hit");
        checkApprox(
                RoundsBalance.applyBurstBudget(burst, 1_200L, 8.0),
                4.0,
                "Second burst hit capped at remaining 4.0");
        checkApprox(
                RoundsBalance.applyBurstBudget(burst, 1_500L, 5.0),
                0.0,
                "Exact 500ms boundary still within window");
        checkApprox(
                RoundsBalance.applyBurstBudget(burst, 1_501L, 12.0),
                8.0,
                "At 501ms only the 1000ms entry expires, leaving 8.0 capacity");
        checkApprox(
                RoundsBalance.applyBurstBudget(burst, 2_002L, 12.0),
                12.0,
                "Burst budget resets cleanly after all entries age past 500ms");

        // Shared sustain (6.0/5s) + SATIATED sub-limit (3.0/5s)
        Deque<RoundsBalance.TimedAmount> satiated = new ArrayDeque<>();
        Deque<RoundsBalance.TimedAmount> sustain = new ArrayDeque<>();
        checkApprox(
                RoundsBalance.applySatiatedBudget(satiated, sustain, 10_000L, 2.0),
                2.0,
                "First satiated heal granted");
        checkApprox(
                RoundsBalance.applySatiatedBudget(satiated, sustain, 12_000L, 2.0),
                1.0,
                "Second satiated heal capped at 3.0 SATIATED limit");
        checkApprox(
                RoundsBalance.remainingSustainBudget(sustain, 12_000L),
                3.0,
                "3.0 card/absorption sustain must remain out of 6.0 after 3.0 SATIATED");
        checkApprox(
                RoundsBalance.applySustainBudget(sustain, 12_500L, 4.0),
                3.0,
                "Card heal uses remaining 3.0 sustain budget");
        checkApprox(
                RoundsBalance.applySatiatedBudget(satiated, sustain, 15_000L, 2.0),
                0.0,
                "Sustain cap holds at exact 5000ms boundary");
        checkApprox(
                RoundsBalance.applySatiatedBudget(satiated, sustain, 17_501L, 5.0),
                3.0,
                "Satiated resets to 3.0 after 5001ms");
        checkApprox(
                RoundsBalance.applySustainBudget(sustain, 17_501L, 5.0),
                3.0,
                "Shared sustain respects 3.0 already spent by satiated in the new window");

        // Effective max HP with Blood Pact (80%) and Glass Cannon (cap 12.0)
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(0.0, false, true),
                16.0,
                "Blood Pact reduces default 20.0 max HP to 80% (16.0)");
        checkApprox(
                RoundsBalance.computeEffectiveMaxHp(4.0, false, true),
                19.2,
                "Blood Pact applies 80% after bonus HP");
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
                RoundsBalance.computeEffectiveMaxHp(25.0, false),
                34.0,
                "Non-Glass Cannon clamps high max HP to 34.0");

        checkApprox(RoundsBalance.clampScale(0.3), 0.75, "Scale min clamp");
        checkApprox(RoundsBalance.clampScale(1.1), 1.1, "Scale mid passthrough");
        checkApprox(RoundsBalance.clampScale(2.2), 1.40, "Scale max clamp");

        checkApprox(RoundsBalance.clampPassiveDr(-0.1), 0.0, "Passive DR min clamp");
        checkApprox(RoundsBalance.clampPassiveDr(0.25), 0.25, "Passive DR mid passthrough");
        checkApprox(RoundsBalance.clampPassiveDr(0.75), 0.35, "Passive DR max clamp");

        checkApprox(RoundsBalance.clampKnockback(0.05), 0.25, "Knockback min clamp");
        checkApprox(RoundsBalance.clampKnockback(1.25), 1.25, "Knockback mid passthrough");
        checkApprox(RoundsBalance.clampKnockback(3.0), 1.80, "Knockback max clamp");

        check(RoundsBalance.applyCooldown(10_000L, 0.80, false) == 6_500L, "CDR must cap at 35%");
        check(
                RoundsBalance.applyCooldown(10_000L, 0.20, false) == 8_000L,
                "20% CDR reduces 10s cooldown to 8s");
        check(
                RoundsBalance.applyCooldown(10_000L, 0.80, true) == 10_000L,
                "Protected cooldowns must ignore CDR completely");

        checkApprox(RoundsBalance.maceSmashBonus(1.49), 0.0, "Mace smash < 1.5 blocks is 0");
        checkApprox(RoundsBalance.maceSmashBonus(2.0), 1.5, "Mace smash at 2 blocks is 1.5");
        checkApprox(RoundsBalance.maceSmashBonus(10.0), 5.0, "Mace smash caps at 5.0");

        checkApprox(RoundsBalance.meteorDamage(3.49), 0.0, "Meteor slam < 3.5 blocks is 0");
        checkApprox(RoundsBalance.meteorDamage(3.5), 3.0, "Meteor slam at 3.5 blocks is 3.0");
        checkApprox(RoundsBalance.meteorDamage(15.0), 5.5, "Meteor slam caps at 5.5");
        checkApprox(
                RoundsBalance.AIRBORNE_MIN_HEIGHT, 0.60, "Airborne height threshold must be 0.60");
    }

    private static void draftEngine() {
        verifyModeProgression(RoundsMode.GROUP, 1, 2, 3);
        verifyModeProgression(RoundsMode.ENDURANCE, 1, 4, 5);
        verifyModeProgression(RoundsMode.DUEL, 1, 6, 7);
        verifyModeProgression(RoundsMode.CHAOS, 1, 4, 5);

        // Starter draft always offers 4 distinct active weapons with MELEE + RANGED via 2 distinct
        // items (W_HARPOON alone must never satisfy both).
        UUID starterP = UUID.randomUUID();
        RoundsDraftEngine starterVerifyEngine =
                new RoundsDraftEngine(RoundsMode.ENDURANCE, new Random(77L));
        for (int i = 0; i < 200; i++) {
            starterVerifyEngine.beginStarterDraft(List.of(starterP));
            List<RoundsCard> offer = starterVerifyEngine.state(starterP).currentOffer;
            check(offer.size() == 4, "Starter draft must offer 4 weapons");
            check(Set.copyOf(offer).size() == 4, "Starter offers must be 4 distinct cards");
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

        // Underdog vs leader choices (everyone gets 4) and extra reroll
        UUID leader = UUID.randomUUID();
        UUID underdog = UUID.randomUUID();
        List<UUID> duelPair = List.of(leader, underdog);
        RoundsStandings standings = new RoundsStandings(duelPair, RoundsMode.GROUP);
        standings.startRound(duelPair);
        standings.recordElimination(underdog);
        standings.finishRound(List.of(leader));

        RoundsDraftEngine betweenEngine = new RoundsDraftEngine(RoundsMode.GROUP, new Random(101L));
        betweenEngine.beginBetweenDraft(duelPair, standings);
        RoundsDraftEngine.DraftState underdogState = betweenEngine.state(underdog);
        RoundsDraftEngine.DraftState leaderState = betweenEngine.state(leader);
        check(underdogState.currentOffer.size() == 4, "Underdog must receive 4 choices");
        check(underdogState.rerollsRemaining == 2, "Underdog must receive extra reroll");
        check(leaderState.currentOffer.size() == 4, "Leader must also receive 4 choices");
        check(leaderState.rerollsRemaining == 1, "Leader gets base 1 reroll");

        // Between-round 4-card offers: 4 distinct eligible active cards; 2nd weapon only in Slot 4
        RoundsDraftEngine.PlayerDeck oneWeaponDeck = new RoundsDraftEngine.PlayerDeck();
        oneWeaponDeck.addCard(RoundsCard.W_KATANA);
        for (int i = 0; i < 300; i++) {
            List<RoundsCard> offer =
                    betweenEngine.rollOffer(oneWeaponDeck, false, false, false, false, 4, Set.of());
            check(offer.size() == 4, "Between-round offer must contain 4 choices");
            check(Set.copyOf(offer).size() == 4, "Between-round offer must have 4 distinct cards");
            for (int slot = 0; slot < offer.size(); slot++) {
                RoundsCard card = offer.get(slot);
                check(
                        card.activePool,
                        "Between-round offer must never contain inactive card: " + card);
                if (slot < 3) {
                    check(
                            !card.isWeapon(),
                            "2nd weapon may only appear in Slot 4, found in slot "
                                    + slot
                                    + ": "
                                    + card);
                }
            }
        }

        // Max 2 weapons and no weapons offered once holding 2 weapons
        RoundsDraftEngine.PlayerDeck cappedWeaponsDeck = new RoundsDraftEngine.PlayerDeck();
        cappedWeaponsDeck.addCard(RoundsCard.W_KATANA);
        cappedWeaponsDeck.addCard(RoundsCard.W_FLAME_BOW);
        cappedWeaponsDeck.addCard(RoundsCard.W_AEGIS_SHIELD);
        check(cappedWeaponsDeck.weaponCount() == 2, "PlayerDeck must enforce MAX_WEAPONS == 2");
        RoundsDraftEngine weaponCapEngine =
                new RoundsDraftEngine(RoundsMode.GROUP, new Random(303L));
        for (int i = 0; i < 200; i++) {
            List<RoundsCard> offer =
                    weaponCapEngine.rollOffer(
                            cappedWeaponsDeck, false, false, false, false, 4, Set.of());
            for (RoundsCard card : offer) {
                check(
                        !card.isWeapon(),
                        "No weapons may be offered once player holds MAX_WEAPONS (2)");
            }
        }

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
        // Multishot/Ricochet/RecoilFlight/EnderShot/WoolPierce
        RoundsDraftEngine.PlayerDeck harpoonDeck = new RoundsDraftEngine.PlayerDeck();
        harpoonDeck.addCard(RoundsCard.W_HARPOON);
        RoundsDraftEngine gateEngine = new RoundsDraftEngine(RoundsMode.GROUP, new Random(404L));
        for (int i = 0; i < 250; i++) {
            List<RoundsCard> offer =
                    gateEngine.rollOffer(harpoonDeck, false, false, false, false, 4, Set.of());
            for (RoundsCard card : offer) {
                check(
                        card != RoundsCard.PHY_MULTISHOT
                                && card != RoundsCard.PHY_RICOCHET
                                && card != RoundsCard.AIR_RECOIL_FLIGHT
                                && card != RoundsCard.PERK_ENDER_SHOT
                                && card != RoundsCard.PERK_WOOL_PIERCE,
                        "W_HARPOON-only deck must never be offered " + card);
            }
        }

        // PERK_WOOL_PIERCE only for Bow / Crossbow (never Frost Orbs)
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

        // EL_CATALYST requires hasStatusSource; EL_PYRO_SKIN alone does NOT satisfy it
        RoundsDraftEngine.PlayerDeck katanaOnlyDeck = new RoundsDraftEngine.PlayerDeck();
        katanaOnlyDeck.addCard(RoundsCard.W_KATANA);
        check(
                !gateEngine.isEligible(katanaOnlyDeck, RoundsCard.EL_CATALYST, false, false, false),
                "EL_CATALYST must not be eligible for W_KATANA alone");
        katanaOnlyDeck.addCard(RoundsCard.EL_PYRO_SKIN);
        check(
                !gateEngine.isEligible(katanaOnlyDeck, RoundsCard.EL_CATALYST, false, false, false),
                "EL_PYRO_SKIN alone must NOT satisfy EL_CATALYST hasStatusSource");
        katanaOnlyDeck.addCard(RoundsCard.EL_IGNITE_CRIT);
        check(
                gateEngine.isEligible(katanaOnlyDeck, RoundsCard.EL_CATALYST, false, false, false),
                "EL_CATALYST must become eligible once a real status source is owned");

        // Counterpick snapshot: opponent with W_FLAME_BOW triggers EL_PYRO_SKIN with hint
        // rounds.counter.fire, never self-counters, and reroll preserves snapshot & avoids prior 4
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
                List<RoundsCard> beforeReroll = defState.currentOffer;
                Map<RoundsDraftEngine.LobbyThreat, Integer> snapshotBefore =
                        defState.threatSnapshot;
                check(counterEngine.reroll(defender, false, false), "Counter reroll must succeed");
                check(
                        defState.threatSnapshot.equals(snapshotBefore),
                        "Reroll must preserve threatSnapshot");
                check(
                        defState.currentOffer.size() == 4
                                && Collections.disjoint(beforeReroll, defState.currentOffer),
                        "Reroll must avoid previous 4 offers when pool allows");
                break;
            }
        }
        check(sawCounterPick, "Expected EL_PYRO_SKIN counterpick with rounds.counter.fire hint");

        // Reroll decrements rerollsRemaining and deals fresh 4-card offer, returns false at 0
        UUID p = UUID.randomUUID();
        RoundsDraftEngine rerollEngine = new RoundsDraftEngine(RoundsMode.GROUP, new Random(202L));
        rerollEngine.beginStarterDraft(List.of(p));
        RoundsDraftEngine.DraftState rerollState = rerollEngine.state(p);
        List<RoundsCard> initialOffer = rerollState.currentOffer;
        check(initialOffer.size() == 4, "Starter draft must offer 4 weapons");
        check(rerollState.rerollsRemaining == 1, "Starter draft begins with 1 reroll");
        check(rerollEngine.reroll(p, false, false), "First reroll must succeed");
        check(rerollState.rerollsRemaining == 0, "Reroll must decrement rerollsRemaining");
        check(
                rerollState.currentOffer.size() == 4
                        && Collections.disjoint(initialOffer, rerollState.currentOffer),
                "Reroll must deal 4 fresh distinct weapons avoiding previous 4");
        List<RoundsCard> afterReroll = rerollState.currentOffer;
        check(!rerollEngine.reroll(p, false, false), "Reroll at 0 must return false");
        check(rerollState.rerollsRemaining == 0, "Rerolls must stay at 0");
        check(rerollState.currentOffer.equals(afterReroll), "Failed reroll must not change offer");

        // Duel mode exclusion and starter exclusion for META_PLAGIARISM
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
        for (RoundsCard card : state.currentOffer) {
            check(card.isWeapon(), mode.id + " starter pick 1 must offer strictly weapons");
        }

        for (int pickIdx = 0; pickIdx < expectedStarterPicks; pickIdx++) {
            if (pickIdx > 0) {
                check(!state.weaponOnlyCurrentPick, mode.id + " perk slot must not be weapon-only");
            }
            check(engine.pick(player, 0, false, false) != null, "Starter pick must succeed");
        }
        check(state.done(), "Starter draft must complete after all starter picks");
        check(
                engine.deck(player).totalCardCount() == expectedStarterPicks,
                mode.id + " deck size after starter draft");

        for (int round = 0; round < betweenRoundsCount; round++) {
            engine.beginBetweenDraft(roster, null);
            RoundsDraftEngine.DraftState between = engine.state(player);
            while (!between.done()) {
                check(engine.pick(player, 0, false, false) != null, "Between pick must succeed");
            }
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

        // Unified non-stacking anti-heal (3s)
        check(!state.hasAntiHeal(1_000L), "Anti-heal initially inactive");
        state.applyAntiHeal(1_000L);
        check(state.hasAntiHeal(3_999L), "Anti-heal lasts 3000ms");
        check(!state.hasAntiHeal(4_000L), "Anti-heal expires at 3000ms");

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
