package magic.model.target;

import magic.model.MagicCard;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;

/** Not the source or the card of it. */
public class MagicOtherCardTargetFilter extends MagicCardFilterImpl {

    private final MagicTargetFilter<MagicCard> targetFilter;

    public MagicOtherCardTargetFilter(final MagicTargetFilter<MagicCard> targetFilter) {
        this.targetFilter=targetFilter;
    }

    private static boolean different(final MagicSource source, final MagicCard target) {
        return target != (source instanceof MagicPermanent permanent ? permanent.getCard() : source);
    }

    @Override
    public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
        return different(source, target) && targetFilter.accept(source,player,target);
    }
    @Override
    public boolean acceptType(final MagicTargetType targetType) {
        return targetFilter.acceptType(targetType);
    }
}
