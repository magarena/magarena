package magic.model.target;

import magic.model.MagicCard;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.MurmurHash3;

public class MagicCMCCardFilter extends MagicCardFilterImpl {

    private final MagicTargetFilter<MagicCard> targetFilter;
    private final Operator operator;
    private final int cmc;

    public MagicCMCCardFilter(final MagicTargetFilter<MagicCard> targetFilter,final Operator operator,final int cmc) {
        this.targetFilter = targetFilter;
        this.operator = operator;
        this.cmc = cmc;
    }

    @Override
    public boolean accept(final MagicSource source,final MagicPlayer player,final MagicCard target) {
        return targetFilter.accept(source,player,target) &&
               operator.cmp(target.getCardDefinition().getConvertedCost(), cmc) ;
    }

    @Override
    public boolean acceptType(final MagicTargetType targetType) {
        return targetFilter.acceptType(targetType);
    }

    // the same each time, as it can be made during the game and is part of state ids
    @Override
    public int hashCode() {
        return Long.hashCode(MurmurHash3.hash(new long[] {getClass().hashCode(), targetFilter.hashCode(), operator.hashCode(), cmc}));
    }
}
