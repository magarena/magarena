package magic.model.stack;

import magic.data.CardDefinitions;
import magic.model.MagicAbility;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicColor;
import magic.model.MagicSubType;
import magic.model.MagicType;

/** What a card is while it is a spell, which depends on how it is cast. */
public enum SpellForm {

    NORMAL,

    /** An Aura instead of a creature. */
    BESTOWED {
        @Override
        boolean hasType(final MagicCard card, final MagicType type) {
            return type != MagicType.Creature && super.hasType(card, type);
        }
        @Override
        boolean hasSubType(final MagicCard card, final MagicSubType subType) {
            return subType == MagicSubType.Aura ||
                !MagicSubType.ALL_CREATURES.contains(subType) && super.hasSubType(card, subType);
        }
    },

    /** A 2/2 creature that has nothing else, for morph. */
    FACE_DOWN {
        @Override
        MagicCardDefinition getCardDefinition(final MagicCardDefinition definition) {
            return CardDefinitions.getCard("Morph");
        }
        @Override
        boolean hasType(final MagicCard card, final MagicType type) {
            return getCardDefinition(null).hasType(type);
        }
        @Override
        boolean hasSubType(final MagicCard card, final MagicSubType subType) {
            return getCardDefinition(null).hasSubType(subType);
        }
        @Override
        boolean hasColor(final MagicCard card, final MagicColor color) {
            return getCardDefinition(null).hasColor(color);
        }
        @Override
        boolean hasAbility(final MagicCard card, final MagicAbility ability) {
            return getCardDefinition(null).hasAbility(ability);
        }
    };

    MagicCardDefinition getCardDefinition(final MagicCardDefinition definition) {
        return definition;
    }

    boolean hasType(final MagicCard card, final MagicType type) {
        return card.hasType(type);
    }

    boolean hasSubType(final MagicCard card, final MagicSubType subType) {
        return card.hasSubType(subType);
    }

    boolean hasColor(final MagicCard card, final MagicColor color) {
        return card.hasColor(color);
    }

    boolean hasAbility(final MagicCard card, final MagicAbility ability) {
        return card.hasAbility(ability);
    }
}
