package magic.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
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
 * <li>"it" is SN. After something else is mentioned, by an event, as a target or as what a static ability affects, it has to be
 * "that creature" or SN.</li>
 * <li>"that player", "that creature" and "that spell" are all RN, which is only one of them for each trigger.</li>
 * <li>X is what was paid for SN, so only a trigger for entering the battlefield knows it.</li>
 * <li>In quotes both SN and "this creature" are whatever has the ability. If the card is named there, as its oracle text shows,
 * and gives the ability to something else, then SN is not the card.</li>
 * </ul>
 * Nothing else is checked in quoted abilities, as SN is then whatever has the ability.
 */
final class MeaningCheck {

    private static final List<MagicRuleEventAction> FROM_BATTLEFIELD = Arrays.asList(
        MagicRuleEventAction.ExilePermOrSpell, MagicRuleEventAction.ReturnPermOrSpell
    );

    /** The rules for who or what is affected, with what RN has to be. */
    private static final List<String> PLAYERS = Arrays.asList("<AffectedPlayers>", "<OnePlayers>");
    private static final List<String> PERMANENTS = Arrays.asList(
        "<AffectedPermanents>", "<OtherPermanents>", "<CounteredPermanents>", "<PermanentsOwn>", "<SelfOrThat>"
    );
    private static final List<String> SPELLS = Collections.singletonList("<Countered>");
    /** The rules in which "it" or "its" is SN. */
    private static final List<String> SELF = Arrays.asList("<JustIt>", "<OtherGroup>", "<Self>", "<ItsOrSelfs>", "<SelfIs>", "<Affected>", "<Itself>");
    /** The rules for what "it" can be about after it is mentioned, besides a target. */
    private static final List<String> OTHERS = Arrays.asList("<Affected>", "<Attached>");

    private static final List<String> TARGET_PLAYERS = Arrays.asList("<TargetPlayer>", "<TargetWho>", "<OnePlayers>");

    private static final Pattern QUOTED = Pattern.compile("\"[^\"]*\"");
    private static final Pattern SN = Pattern.compile("(?i)\\bsn\\b");
    private static final Pattern X = Pattern.compile("(?i)(?<![{\\w])x(?![}\\w])");
    private static final Pattern X_IS = Pattern.compile("(?i)\\bwhere x is\\b");
    private static final Pattern PAY_X = Pattern.compile("(?i)\\bpay (\\{[^}]*})*\\{x}");

    private final MagicCardDefinition card;
    // in the text before the part that is checked
    private boolean isNamed;
    private boolean isOtherNamed;

    private MeaningCheck(final MagicCardDefinition aCard) {
        card = aCard;
    }

    /** Throws ScriptParseException if the ability or effect can not mean on this card what it would be read as. */
    static void check(final ParseTree text, final MagicCardDefinition card) {
        // tests also have cards without types
        if (!card.getCardType().isEmpty()) {
            final MeaningCheck check = new MeaningCheck(card);
            if (text.getLabel() == AbilityGrammar.Form.Triggered) {
                check.checkTrigger(text.child("ability"));
            } else {
                check.checkIt(text);
            }
            check.checkGiven(text);
            check.checkSelf(text, false);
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
        parts.remove(tree.child("riders"));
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

    private void checkTrigger(final ParseTree trigger) {
        final ParseTree effect = trigger.child("effect");
        if (effect == null) {
            return;
        }
        final ParseTree event = trigger.child("event");
        isOtherNamed = event != null && isAboutOther(event);
        checkIt(effect);
        for (final TriggerBuilder.Part part : TriggerBuilder.parts(trigger)) {
            final Set<Reference> known = TriggerReferences.get(part);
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

    /** Goes through the text in order. After SN is mentioned "it" can be about SN. */
    private void checkIt(final ParseTree tree) {
        if (tree.getChildren().isEmpty()) {
            isNamed |= SN.matcher(QUOTED.matcher(tree.getText()).replaceAll("")).find();
            return;
        }
        if (isOtherNamed && !isNamed && isIt(tree)) {
            throw new ScriptParseException(
                "\"" + tree.getText() + "\" is read as SN, but something else is mentioned before it, " +
                "so it has to be SN or what else is meant, such as \"that creature\""
            );
        }
        withRiders(tree).forEach(this::checkIt);
        isOtherNamed |= OTHERS.contains(tree.getSymbol()) ? !tree.getText().matches("(?i)sn|it") : isTarget(tree);
    }

    /** A player is not something that "it" can be about. */
    private static boolean isTarget(final ParseTree tree) {
        return !TARGET_PLAYERS.contains(tree.getSymbol()) && tree.getChildren().stream().anyMatch(part -> part.getSymbol().equals("target"));
    }

    private static boolean isIt(final ParseTree tree) {
        final String text = tree.getText();
        return SELF.contains(tree.getSymbol()) && text.matches("(?i)it('?s)?")
            || tree.getLabel() == MagicAmountFactory.AllCountersOnSource
            || tree.getSymbol().equals("<CountedOne>") && text.equalsIgnoreCase("creature blocking it");
    }

    /** In an ability that is given to something else SN is what has the ability, and not the card that is named there. */
    private void checkGiven(final ParseTree tree) {
        if (tree.getSymbol().equals("<Clause>") || tree.getSymbol().equals("<Is>")) {
            final ParseTree affected = tree.child("affected") != null ? tree.child("affected") : tree.child("wordrun");
            if (affected != null && !affected.getText().matches("(?i)sn|it") && isNamedInQuotes(tree.getText(), "SN")
                && (isNamedInQuotes(card.getText(), card.getName()) || isNamedInQuotes(card.getText(), card.getName().split(",")[0]))) {
                throw new ScriptParseException("SN is read as what has the ability, and not as " + card.getName() + ", in \"" + tree.getText() + "\"");
            }
        }
        tree.getChildren().forEach(this::checkGiven);
    }

    private static boolean isNamedInQuotes(final String text, final String name) {
        final Pattern named = Pattern.compile("(?i)(?<!\\w)" + Pattern.quote(name) + "(?!\\w)");
        final Matcher quoted = QUOTED.matcher(text);
        while (quoted.find()) {
            if (named.matcher(quoted.group()).find()) {
                return true;
            }
        }
        return false;
    }

    private static void checkReferences(final ParseTree tree, final Set<Reference> known) {
        final Object label = tree.getLabel();
        if (label == EffectBuilder.Target.RN) {
            if (PLAYERS.contains(tree.getSymbol())) {
                TriggerReferences.require(Reference.Player, known, tree.getText());
            } else if (PERMANENTS.contains(tree.getSymbol())) {
                TriggerReferences.require(Reference.Permanent, known, tree.getText());
            } else if (SPELLS.contains(tree.getSymbol())) {
                TriggerReferences.require(Reference.Spell, known, tree.getText());
            }
        } else if (label == MagicAmountFactory.RN_Power) {
            TriggerReferences.require(Reference.Permanent, known, tree.getText());
        }
        withRiders(tree).forEach(part -> checkReferences(part, known));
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
