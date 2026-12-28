package magic.model.target;

import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;

/**
 * Not what the source, an equipment or aura, is already attached to. It asks the source for this instead of keeping the
 * id of that permanent, which can be another one in the same state and would be part of the state id.
 */
public class MagicNotAttachedTargetFilter extends MagicPermanentFilterImpl {

    private final MagicTargetFilter<MagicPermanent> targetFilter;

    public MagicNotAttachedTargetFilter(final MagicTargetFilter<MagicPermanent> aTargetFilter) {
        targetFilter = aTargetFilter;
    }

    @Override
    public boolean accept(final MagicSource source, final MagicPlayer player, final MagicPermanent target) {
        return targetFilter.accept(source, player, target) &&
               !(source instanceof MagicPermanent permanent &&
                 (permanent.getEquippedCreature() == target || permanent.getEnchantedPermanent() == target));
    }

    @Override
    public boolean acceptType(final MagicTargetType targetType) {
        return targetFilter.acceptType(targetType);
    }
}
