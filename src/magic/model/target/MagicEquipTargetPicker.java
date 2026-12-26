package magic.model.target;

import java.util.Collections;
import java.util.Set;

import magic.model.MagicAbility;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicPowerToughness;
import magic.model.ValueHash;
import magic.model.mstatic.MagicStatic;

public class MagicEquipTargetPicker extends MagicTargetPicker<MagicPermanent> {

    private final Set<MagicAbility> givenAbilityFlags = MagicAbility.noneOf();
    private final int givenPower;
    private final int givenToughness;

    public MagicEquipTargetPicker(final MagicPermanent equipment) {
        final MagicPowerToughness givenPT = new MagicPowerToughness(0,0);
        // determine given ability and given pt of equipment from list of static abilities
        for (final MagicStatic mstatic : equipment.getStatics()) {
            mstatic.modAbilityFlags(equipment, MagicPermanent.NONE, givenAbilityFlags);
            mstatic.modPowerToughness(equipment, MagicPermanent.NONE, givenPT);
        }
        givenPower = givenPT.power();
        givenToughness = givenPT.toughness();
    }

    // the same each time, as it can be made during the game and is part of the state id of an event
    @Override
    public int hashCode() {
        return ValueHash.of(this, givenAbilityFlags, givenPower, givenToughness);
    }

    @Override
    protected int getTargetScore(final MagicGame game,final MagicPlayer player,final MagicPermanent permanent) {
        // penalty when already equipped
        int penalty = permanent.isEquipped() ? 3 : 0;

        // penalty when there is an overlap between abilities
        if (!Collections.disjoint(givenAbilityFlags, permanent.getAbilityFlags())) {
            penalty+=6;
        }

        final MagicPowerToughness pt = permanent.getPowerToughness();
        final boolean defensive = givenToughness > givenPower;

        // Defensive
        if (defensive) {
            return 20-pt.toughness()-penalty;
        } else {
        // Offensive
            return 1+pt.power()*2-pt.toughness()-penalty;
        }
    }
}
