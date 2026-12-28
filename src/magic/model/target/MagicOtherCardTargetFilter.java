package magic.model.target;

import magic.model.MagicCard;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;

// Permanent reference can not be used because game is copied.
public class MagicOtherCardTargetFilter extends MagicCardFilterImpl {

    private final MagicTargetFilter<MagicCard> targetFilter;
    private final long id;

    /** Not the source or the card of it. */
    public MagicOtherCardTargetFilter(final MagicTargetFilter<MagicCard> targetFilter) {
        this.targetFilter=targetFilter;
        this.id=0;
    }

    /** Only to use at once and not for the choice of an event, as the id is not always the same in the same state. */
    public MagicOtherCardTargetFilter(final MagicTargetFilter<MagicCard> targetFilter,final MagicCard invalidCard) {
        this.targetFilter=targetFilter;
        this.id=invalidCard.getId();
    }

    private static boolean different(final MagicSource source, final MagicCard target) {
        return target != (source instanceof MagicPermanent permanent ? permanent.getCard() : source);
    }

    @Override
    public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
        return targetFilter.accept(source,player,target) &&
               (id != 0 ? id != target.getId() : different(source, target));
    }
    @Override
    public boolean acceptType(final MagicTargetType targetType) {
        return targetFilter.acceptType(targetType);
    }
}
