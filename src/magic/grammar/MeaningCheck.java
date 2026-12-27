package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import magic.data.EnglishPlural;
import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicAmountFactory;
import magic.model.MagicCardDefinition;
import magic.model.event.MagicRuleEventAction;
import magic.model.target.DetectedPrefixes;

/**
 * Refuses text of a card that would be read as something other than what it says, or that refers to something that is not
 * known, so that the script has to name what is meant. This depends on the card and on other parts of the text, so it is
 * not part of the grammar:
 * <ul>
 * <li>"other creatures" are those other than SN. If SN is not a creature then it has to be about something else, such as
 * the target or the enchanted creature.</li>
 * <li>"When SN dies, exile SN" does nothing, as SN is not on the battlefield anymore. It has to be "exile SN from the graveyard".</li>
 * <li>"it" is SN. After an event that is about something else it has to be "that creature" or SN.</li>
 * <li>"that player", "that creature" and "that spell" are all RN, which is only one of them for each trigger.</li>
 * <li>X is what was paid for SN, so only a trigger for entering the battlefield knows it.</li>
 * <li>In quotes both SN and "this creature" are whatever has the ability. If "this creature" does something for each counter
 * on SN, then the counters are meant to be those on the card.</li>
 * </ul>
 * Nothing else is checked in quoted abilities, as SN is then whatever has the ability.
 */
final class MeaningCheck {

    private static final List<MagicRuleEventAction> FROM_BATTLEFIELD = Arrays.asList(
        MagicRuleEventAction.ExilePermOrSpell, MagicRuleEventAction.ReturnPermOrSpell
    );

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

    private final MagicCardDefinition card;

    private MeaningCheck(final MagicCardDefinition aCard) {
        card = aCard;
    }

    private static void known(final Set<Reference> references, final MagicAbility... abilities) {
        for (final MagicAbility ability : abilities) {
            KNOWN.put(ability, references);
        }
    }

    /** Throws ScriptParseException if the ability or effect can not mean on this card what it would be read as. */
    static void check(final ParseTree text, final MagicCardDefinition card) {
        // tests also have cards without types
        if (!card.getCardType().isEmpty()) {
            checkQuotes(text.getText());
            if (text.getLabel() == AbilityGrammar.Form.Triggered) {
                checkTrigger(text.child("ability"));
            }
            new MeaningCheck(card).checkSelf(text, false);
        }
    }

    /** Checks "other" and what is done to SN after it died. */
    private void checkSelf(final ParseTree tree, final boolean isDead) {
        if (isOther(tree)) {
            return;
        }
        if (isDead && FROM_BATTLEFIELD.contains(tree.getLabel())) {
            throw new ScriptParseException("SN is not on the battlefield, so it has to be \"SN from the graveyard\" in \"" + tree.getText() + "\"");
        }
        final boolean isDeadNow = isDead || isDeathOfSelf(tree.child("event"));
        withRiders(tree).forEach(part -> checkSelf(part, isDeadNow));
    }

    /** The parts of the text in order, with the riders parsed. */
    private static List<ParseTree> withRiders(final ParseTree tree) {
        if (tree.child("riders") == null) {
            return tree.getChildren();
        }
        final List<ParseTree> parts = new ArrayList<>(tree.getChildren());
        parts.addAll(tree.getRiders());
        return parts;
    }

    private static boolean isDeathOfSelf(final ParseTree event) {
        return event != null
            && event.child("subject") != null
            && event.child("subject").getLabel() == TriggerBuilder.Subject.Self
            && event.child("verb").getLabel() == TriggerBuilder.Verb.Dies
            && event.child("verb2") == null;
    }

    /** Returns false if it is not about other permanents. */
    private boolean isOther(final ParseTree tree) {
        if (!tree.getText().toLowerCase().matches("(all |each )?other .*")) {
            return false;
        }
        final List<ParseTree> descriptions = TargetBuilder.parse(tree.getText());
        if (descriptions.size() != 1 || descriptions.get(0).getLabel() != TargetBuilder.Form.Other) {
            return false;
        }
        final ParseTree described = descriptions.get(0).child("described");
        if (described.getLabel() == TargetBuilder.Kind.Permanent && !canBeCard(described.child("is"))) {
            throw new ScriptParseException(
                "\"" + tree.getText() + "\" is read as other than SN, but " + card.getName() + " is not one of them, " +
                "so it has to say other than what, such as \"other than enchanted creature\", \"other than RN\" or \"other than *that creature*\""
            );
        }
        return true;
    }

    /** Whether the card has the types that are described. Any other quality can change. */
    private boolean canBeCard(final ParseTree description) {
        if (description.getLabel() == Quality.EITHER) {
            return canBeCard(description.child("is")) || canBeCard(description.child("or"));
        }
        if (description.getLabel() != null) {
            return true;
        }
        return description.children().isEmpty()
            ? canBeCard(EnglishPlural.singular(description.getText()))
            : description.children().values().stream().allMatch(this::canBeCard);
    }

    private boolean canBeCard(final String word) {
        if (word.toLowerCase().startsWith("non")) {
            // not the opposite, as most words have nothing to do with types
            return true;
        }
        final DetectedPrefixes detected = DetectedPrefixes.parseFrom(word);
        if (detected.type != null) {
            return card.hasType(detected.type);
        }
        return detected.subType == null || card.hasSubType(detected.subType) || card.hasAbility(MagicAbility.Changeling);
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
            checkIt(effect, false);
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

    /** After SN is mentioned "it" can be about SN. Returns whether it is mentioned before the end of the text. */
    private static boolean checkIt(final ParseTree tree, final boolean isNamedBefore) {
        if (tree.getChildren().isEmpty()) {
            return isNamedBefore || SN.matcher(QUOTED.matcher(tree.getText()).replaceAll("")).find();
        }
        if (!isNamedBefore && SELF.contains(tree.getSymbol()) && tree.getText().matches("(?i)its?")) {
            throw new ScriptParseException(
                "\"" + tree.getText() + "\" is read as SN, but the event is about something else, " +
                "so it has to be SN or \"that creature\""
            );
        }
        boolean isNamed = isNamedBefore;
        for (final ParseTree part : withRiders(tree)) {
            isNamed = checkIt(part, isNamed);
        }
        return isNamed;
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
        withRiders(tree).forEach(part -> checkReferences(part, known));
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
