package magic.model.target;

import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;

/** Not the source or the card of it. */
public class MagicOtherTargetFilter extends MagicTargetFilterImpl {

    private final MagicTargetFilter<MagicTarget> targetFilter;

    public MagicOtherTargetFilter(final MagicTargetFilter<MagicTarget> aTargetFilter) {
        targetFilter = aTargetFilter;
    }

    private static boolean different(final MagicSource source, final MagicTarget target) {
        final MagicSource sourceCard = source instanceof MagicPermanent permanent ? permanent.getCard() : source;
        return source != target && sourceCard != target;
    }

    @Override
    public boolean accept(final MagicSource source,final MagicPlayer player,final MagicTarget target) {
        return different(source, target) && targetFilter.accept(source,player,target);
    }

    @Override
    public boolean acceptType(final MagicTargetType targetType) {
        return targetFilter.acceptType(targetType);
    }
}
