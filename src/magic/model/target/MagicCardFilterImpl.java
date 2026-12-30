package magic.model.target;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import magic.model.MagicAbility;
import magic.model.MagicCard;
import magic.model.MagicColor;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.MagicSubType;
import magic.model.MagicType;
import magic.model.ValueHash;
import magic.model.event.MagicEvent;

public abstract class MagicCardFilterImpl implements MagicTargetFilter<MagicCard> {

    /** Is of all that it keeps, as it can be made during the game and is part of the state id of a choice. */
    @Override
    public int hashCode() {
        return ValueHash.of(this);
    }

    @Override
    public List<MagicCard> filter(final MagicSource source) {
        return filter(source, source.getController(), MagicTargetHint.None);
    }

    // needed for groovy static checking as it does not find default methods
    @Override
    public List<MagicCard> filter(final MagicSource source, final MagicPlayer player) {
        return filter(source, player, MagicTargetHint.None);
    }

    @Override
    public List<MagicCard> filter(final MagicPlayer player) {
        return filter(MagicSource.NONE, player, MagicTargetHint.None);
    }

    @Override
    public List<MagicCard> filter(final MagicEvent event) {
        return filter(event.getSource(), event.getPlayer(), MagicTargetHint.None);
    }

    @Override
    public List<MagicCard> filter(final MagicSource source, final MagicPlayer player, final MagicTargetHint targetHint) {
        final List<MagicCard> targets = new ArrayList<>();

        // Cards in graveyard
        if (acceptType(MagicTargetType.Graveyard)) {
            add(source, player, player.getGraveyard(), targets, false);
        }

        // Cards in opponent's graveyard
        if (acceptType(MagicTargetType.OpponentsGraveyard)) {
            add(source, player, player.getOpponent().getGraveyard(), targets, false);
        }

        // Cards in opponent's exile
        if (acceptType(MagicTargetType.OpponentsExile)) {
            add(source, player, player.getOpponent().getExile(), targets, false);
        }

        // Cards in hand
        if (acceptType(MagicTargetType.Hand)) {
            add(source, player, player.getHand(), targets, false);
        }

        // Cards in library
        if (acceptType(MagicTargetType.Library)) {
            // only consider unique cards, possible as cards in library will not be counted
            add(source, player, player.getLibrary(), targets, true);
        }

        return targets;
    }

    private void add(final MagicSource source, final MagicPlayer player, final List<MagicCard> cards, final List<MagicCard> targets, final boolean library) {
        final Set<Long> added = new HashSet<>();
        for (final MagicCard card : cards) {
            if (acceptsKnown(this, source, player, card, library) && (library == false || added.add(getKnownContentId(card)))) {
                targets.add(card);
            }
        }
    }

    /**
     * True if the player knows that the filter accepts the card. A card that is hidden from the AI is not accepted, as it looks
     * like a 1/1 creature. But in the library it is, as the player looks at the cards when searching it.
     */
    public static boolean acceptsKnown(
        final MagicTargetFilter<? super MagicCard> filter,
        final MagicSource source,
        final MagicPlayer player,
        final MagicCard card,
        final boolean isLibrary
    ) {
        final int old = card.getSeenBy();
        if (isLibrary) {
            card.setSeenBy(MagicCard.SEEN_BY_ALL);
        }
        try {
            return card.isKnown() && filter.accept(source, player, card);
        } finally {
            card.setSeenBy(old);
        }
    }

    private static long getKnownContentId(final MagicCard card) {
        final int old = card.getSeenBy();
        card.setSeenBy(MagicCard.SEEN_BY_ALL);
        try {
            return card.getContentId();
        } finally {
            card.setSeenBy(old);
        }
    }

    @Override
    public boolean acceptType(final MagicTargetType targetType) {
        return false;
    }

    public MagicCardFilterImpl or(final MagicType type) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) || target.hasType(type);
            }
        };
    }
    public MagicCardFilterImpl or(final MagicSubType subType) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) || target.hasSubType(subType);
            }
        };
    }
    public MagicCardFilterImpl or(final MagicColor color) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) || target.hasColor(color);
            }
        };
    }
    public MagicCardFilterImpl or(final MagicAbility ability) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) || target.hasAbility(ability);
            }
        };
    }
    public MagicCardFilterImpl and(final MagicType type) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) && target.hasType(type);
            }
        };
    }
    public MagicCardFilterImpl and(final MagicSubType subType) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) && target.hasSubType(subType);
            }
        };
    }

    /**
     * @param color required color
     * @return return filter with additional condition for target having given color
     */
    public MagicCardFilterImpl and(final MagicColor color) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) && target.hasColor(color);
            }
        };
    }

    /**
     * @param ability required ability
     * @return return filter with additional condition for target having given ability
     */
    public MagicCardFilterImpl and(final MagicAbility ability) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) && target.hasAbility(ability);
            }
        };
    }

    /**
     * @return return filter with additional condition for target being a card that defines a permanent
     */
    public MagicCardFilterImpl permanent() {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) && target.isPermanentCard();
            }
        };
    }

    /**
     * @param n CMC limit
     * @return return filter with additional condition for target's converted mana cost being less or equal to given limit
     */
    public MagicCardFilterImpl cmcLEQ(final int n) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) && target.getConvertedCost() <= n;
            }
        };
    }
    public MagicCardFilterImpl cmcLT(final int n) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) && target.getConvertedCost() < n;
            }
        };
    }

    /**
     * @param n power limit
     * @return return filter with additional condition for target's power being less or equal to given limit
     */
    public MagicCardFilterImpl powerLEQ(final int n) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target) && target.getPower() <= n;
            }
        };
    }
    public MagicCardFilterImpl from(final MagicTargetType location) {
        final MagicCardFilterImpl curr = this;
        return new MagicCardFilterImpl() {
            @Override
            public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
                return curr.accept(source, player, target);
            }
            @Override
            public boolean acceptType(final MagicTargetType targetType) {
                return curr.acceptType(targetType) || targetType == location;
            }
        };
    }

    /** Not the source or the card of it. */
    public MagicCardFilterImpl other() {
        return new MagicOtherCardTargetFilter(this);
    }
}
