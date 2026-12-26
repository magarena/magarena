package magic.grammar;

import java.util.Arrays;
import java.util.List;

import magic.data.EnglishPlural;
import magic.exception.ScriptParseException;
import magic.model.MagicAbility;
import magic.model.MagicCardDefinition;
import magic.model.event.MagicRuleEventAction;
import magic.model.target.DetectedPrefixes;

/**
 * Refuses text of a card that would be read as something other than what it says, so that the script has to name what is
 * meant. This depends on the card, so it is not part of the grammar:
 * <ul>
 * <li>"other creatures" are those other than SN. If SN is not a creature then it has to be about something else, such as
 * the target or the enchanted creature.</li>
 * <li>"When SN dies, exile SN" does nothing, as SN is not on the battlefield anymore. It has to be "exile SN from the graveyard".</li>
 * <li>"it", "that player" and X are those that the trigger knows, see {@link ReferenceCheck}.</li>
 * </ul>
 * Quoted abilities are not checked, as SN is then whatever has the ability.
 */
final class MeaningCheck {

    private static final List<MagicRuleEventAction> FROM_BATTLEFIELD = Arrays.asList(
        MagicRuleEventAction.ExilePermOrSpell, MagicRuleEventAction.ReturnPermOrSpell
    );

    private final MagicCardDefinition card;

    private MeaningCheck(final MagicCardDefinition aCard) {
        card = aCard;
    }

    /** Throws ScriptParseException if the ability or effect can not mean on this card what it would be read as. */
    static void check(final ParseTree text, final MagicCardDefinition card) {
        // tests also have cards without types
        if (!card.getCardType().isEmpty()) {
            ReferenceCheck.check(text);
            new MeaningCheck(card).check(text, false);
        }
    }

    private void check(final ParseTree tree, final boolean isDead) {
        if (isOther(tree)) {
            return;
        }
        if (isDead && FROM_BATTLEFIELD.contains(tree.getLabel())) {
            throw new ScriptParseException("SN is not on the battlefield, so it has to be \"SN from the graveyard\" in \"" + tree.getText() + "\"");
        }
        final boolean isDeadNow = isDead || isDeathOfSelf(tree.child("event"));
        tree.getChildren().forEach(child -> check(child, isDeadNow));
        if (tree.child("riders") != null) {
            tree.getRiders().forEach(rider -> check(rider, isDeadNow));
        }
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
}
