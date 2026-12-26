package magic.grammar;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAmountFactory;

/**
 * Refuses an ability if its effect refers to something that it does not know, or would be read as something else:
 * <ul>
 * <li>"it" is SN. After an event that is about something else it has to be "that creature" or SN.</li>
 * <li>"that player", "that creature" and "that spell" are all RN, which is only one of them for each trigger.</li>
 * <li>X is what was paid for SN, so only a trigger for entering the battlefield knows it.</li>
 * <li>In quotes both SN and "this creature" are whatever has the ability. If "this creature" does something for each counter
 * on SN, then the counters are meant to be those on the card.</li>
 * </ul>
 */
final class ReferenceCheck {

    /** What RN can be. */
    private enum Reference {
        Player,
        Permanent,
        Spell,
        PayedCost
    }

    /** What RN is for the triggers of an ability, not present if it is not known here. */
    private static final Map<MagicAbility, Set<Reference>> KNOWN = new EnumMap<>(MagicAbility.class);
    static {
        known(EnumSet.of(Reference.Player),
            MagicAbility.EachUpkeepEffect, MagicAbility.OppUpkeepEffect,
            MagicAbility.EachDrawStepEffect, MagicAbility.YourDrawStepEffect, MagicAbility.OppDrawStepEffect,
            MagicAbility.EndStepEffect,
            MagicAbility.YouCastSpellEffect, MagicAbility.OpponentCastSpellEffect, MagicAbility.PlayerCastSpellEffect,
            MagicAbility.WhenDrawCard, MagicAbility.WhenOppDrawCard, MagicAbility.WhenPlayerDrawCard,
            MagicAbility.WheneverOpponentDiscard, MagicAbility.WheneverPlayerDiscard, MagicAbility.WheneverYouCycleOrDiscard
        );
        known(EnumSet.of(Reference.Permanent),
            MagicAbility.OtherEntersEffect, MagicAbility.SelfOrAnotherEntersEffect,
            MagicAbility.OtherYouControlEntersEffect, MagicAbility.SelfOrAnotherYouControlEntersEffect,
            MagicAbility.OtherOppControlEntersEffect,
            MagicAbility.LeavesEffect, MagicAbility.SelfOrAnotherLeavesEffect,
            MagicAbility.OtherDiesEffect, MagicAbility.SelfOrAnotherDiesEffect,
            MagicAbility.AnyAttacksEffect, MagicAbility.AnyAttacksAloneEffect, MagicAbility.AnyAttacksYouEffect,
            MagicAbility.AnyAttacksNotBlockedEffect,
            MagicAbility.CreatureBlocksEffect, MagicAbility.BlocksCreatureEffect,
            MagicAbility.BecomesBlockedEffect, MagicAbility.BecomesBlockedByEffect,
            MagicAbility.DamageToAny, MagicAbility.DamageToYou, MagicAbility.DealtDamage,
            MagicAbility.AnyTappedEffect, MagicAbility.UntappedEffect, MagicAbility.WhenTargeted, MagicAbility.WhenOtherFaceUpEffect,
            MagicAbility.YouSacrificeEffect, MagicAbility.PlayerSacrificeEffect
        );
        // depends on what is dealt damage
        known(EnumSet.of(Reference.Player, Reference.Permanent), MagicAbility.DamageToTarget);
        known(EnumSet.of(Reference.Spell), MagicAbility.WhenSNTargeted, MagicAbility.WhenYouTargeted);
        known(EnumSet.of(Reference.PayedCost),
            MagicAbility.EntersEffect, MagicAbility.EntersKickedEffect, MagicAbility.EntersSurgeEffect, MagicAbility.EntersSpectacleEffect
        );
        known(EnumSet.noneOf(Reference.class),
            MagicAbility.YourUpkeepEffect, MagicAbility.YourEndStepEffect, MagicAbility.BeginCombatEffect, MagicAbility.EndCombatEffect,
            MagicAbility.HeroicEffect, MagicAbility.BattalionEffect, MagicAbility.WhenGainLife, MagicAbility.CycleEffect,
            MagicAbility.CycleOtherEffect, MagicAbility.Chapter, MagicAbility.YouCastSN
        );
    }

    /** The rules for who or what is affected, with what RN has to be. */
    private static final List<String> PLAYERS = Arrays.asList("<AffectedPlayers>", "<OnePlayers>");
    private static final List<String> PERMANENTS = Arrays.asList(
        "<AffectedPermanents>", "<OtherPermanents>", "<CounteredPermanents>", "<PermanentsOwn>", "<SelfOrThat>"
    );
    private static final List<String> SPELLS = Collections.singletonList("<Countered>");
    /** The rules in which "it" or "its" is SN. */
    private static final List<String> SELF = Arrays.asList("<JustIt>", "<OtherGroup>", "<Self>", "<ItsOrSelfs>");

    private static final Pattern QUOTED = Pattern.compile("\"[^\"]*\"");
    private static final Pattern THIS = Pattern.compile("(?i)\\bthis (creature|permanent|land|artifact|enchantment)\\b");
    private static final Pattern COUNTERS_ON_SN = Pattern.compile("(?i)\\b(number of|for each) \\S+ counters? on sn\\b");
    private static final Pattern SN = Pattern.compile("(?i)\\bsn\\b");
    private static final Pattern X = Pattern.compile("(?i)(?<![{\\w])x(?![}\\w])");
    private static final Pattern X_IS = Pattern.compile("(?i)\\bwhere x is\\b");
    private static final Pattern PAY_X = Pattern.compile("(?i)\\bpay (\\{[^}]*})*\\{x}");

    private ReferenceCheck() {}

    private static void known(final Set<Reference> references, final MagicAbility... abilities) {
        for (final MagicAbility ability : abilities) {
            KNOWN.put(ability, references);
        }
    }

    /** For an ability of a card, which is parsed in one of the forms of AbilityGrammar. */
    static void check(final ParseTree ability) {
        checkQuotes(ability.getText());
        if (ability.getLabel() == AbilityGrammar.Form.Triggered) {
            checkTrigger(ability.child("ability"));
        }
    }

    private static void checkQuotes(final String text) {
        final Matcher quoted = QUOTED.matcher(text);
        while (quoted.find()) {
            if (THIS.matcher(quoted.group()).find() && COUNTERS_ON_SN.matcher(quoted.group()).find()) {
                throw new ScriptParseException(
                    "counters on SN are read as those on what has the ability, the same as \"this creature\", in " + quoted.group()
                );
            }
        }
    }

    private static void checkTrigger(final ParseTree trigger) {
        final ParseTree effect = trigger.child("effect");
        if (effect == null) {
            return;
        }
        final ParseTree event = trigger.child("event");
        if (event != null && isAboutOther(event)) {
            checkIt(effect, new boolean[1]);
        }
        for (final TriggerBuilder.Part part : TriggerBuilder.parts(trigger)) {
            final Set<Reference> known = KNOWN.get(part.getAbility());
            if (known != null) {
                checkReferences(effect, known);
                checkX(effect, known);
            }
        }
    }

    /** Whether "it" would be about something other than SN. Without a subject there is only SN. */
    private static boolean isAboutOther(final ParseTree event) {
        if (event.child("subject") != null) {
            return event.child("subject").getLabel() != TriggerBuilder.Subject.Self;
        }
        final ParseTree action = event.child("action");
        return action != null && Arrays.asList(
            TriggerBuilder.Action.CastsSpell, TriggerBuilder.Action.Sacrifices
        ).contains(action.getLabel());
    }

    /** After SN is mentioned "it" can be about SN. */
    private static void checkIt(final ParseTree tree, final boolean[] isNamed) {
        if (tree.getChildren().isEmpty()) {
            isNamed[0] |= SN.matcher(QUOTED.matcher(tree.getText()).replaceAll("")).find();
            return;
        }
        if (!isNamed[0] && SELF.contains(tree.getSymbol()) && tree.getText().matches("(?i)its?")) {
            throw new ScriptParseException(
                "\"" + tree.getText() + "\" is read as SN, but the event is about something else, " +
                "so it has to be SN or \"that creature\""
            );
        }
        tree.getChildren().forEach(child -> checkIt(child, isNamed));
        if (tree.child("riders") != null) {
            tree.getRiders().forEach(rider -> checkIt(rider, isNamed));
        }
    }

    private static void checkReferences(final ParseTree tree, final Set<Reference> known) {
        final Object label = tree.getLabel();
        if (label == EffectBuilder.Target.RN) {
            if (PLAYERS.contains(tree.getSymbol())) {
                require(Reference.Player, known, tree);
            } else if (PERMANENTS.contains(tree.getSymbol())) {
                require(Reference.Permanent, known, tree);
            } else if (SPELLS.contains(tree.getSymbol())) {
                require(Reference.Spell, known, tree);
            }
        } else if (label == MagicAmountFactory.RN_Power) {
            require(Reference.Permanent, known, tree);
        }
        tree.getChildren().forEach(child -> checkReferences(child, known));
        if (tree.child("riders") != null) {
            tree.getRiders().forEach(rider -> checkReferences(rider, known));
        }
    }

    private static void require(final Reference reference, final Set<Reference> known, final ParseTree tree) {
        if (!known.contains(reference)) {
            throw new ScriptParseException(
                "RN has to be a " + reference.name().toLowerCase() + " here, but for this trigger it is " +
                (known.isEmpty() ? "nothing" : known.toString()) + " in \"" + tree.getText() + "\""
            );
        }
    }

    private static void checkX(final ParseTree effect, final Set<Reference> known) {
        final String text = QUOTED.matcher(effect.getText()).replaceAll("");
        if (!X.matcher(text).find() || X_IS.matcher(text).find()) {
            return;
        }
        if (!known.contains(Reference.PayedCost)) {
            throw new ScriptParseException("X is not known for this trigger in \"" + text + "\"");
        }
        if (PAY_X.matcher(text).find()) {
            throw new ScriptParseException("X is read as what was paid for SN, and not as this payment, in \"" + text + "\"");
        }
    }
}
