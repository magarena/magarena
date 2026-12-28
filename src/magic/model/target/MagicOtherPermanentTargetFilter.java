package magic.model.target;

import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;

/**
 * Not the source. Does not have a permanent or its id, as the game is copied and the id is not always the same in the same
 * state.
 */
public class MagicOtherPermanentTargetFilter extends MagicPermanentFilterImpl {

    private final MagicTargetFilter<MagicPermanent> targetFilter;

    public MagicOtherPermanentTargetFilter(final MagicTargetFilter<MagicPermanent> aTargetFilter) {
        targetFilter = aTargetFilter;
    }

    @Override
    public boolean accept(final MagicSource source,final MagicPlayer player,final MagicPermanent target) {
        return source != target && targetFilter.accept(source,player,target);
    }

    @Override
    public boolean acceptType(final MagicTargetType targetType) {
        return targetFilter.acceptType(targetType);
    }
}
