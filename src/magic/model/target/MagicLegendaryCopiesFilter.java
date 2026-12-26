package magic.model.target;

import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.MagicType;
import magic.model.MurmurHash3;

public class MagicLegendaryCopiesFilter extends MagicPermanentFilterImpl {

    private final String name;

    public MagicLegendaryCopiesFilter(final String name) {
        this.name=name;
    }

    @Override
    public boolean accept(final MagicSource source,final MagicPlayer player,final MagicPermanent target) {
        return target.isName(name) &&
               target.hasType(MagicType.Legendary) &&
               target.isController(player);
    }

    // the same each time, as it is made during the game and is part of the state id of a choice
    @Override
    public int hashCode() {
        return Long.hashCode(MurmurHash3.hash(new long[] {getClass().hashCode(), name.hashCode()}));
    }
}
