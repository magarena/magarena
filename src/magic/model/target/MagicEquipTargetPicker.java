package magic.model.target;


import magic.model.FixedSet;
import magic.model.MagicAbility;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicPowerToughness;
import magic.model.mstatic.MagicStatic;

public class MagicEquipTargetPicker extends MagicTargetPicker<MagicPermanent> {

    private final FixedSet<MagicAbility> givenAbilityFlags;
    private final int givenPower;
    private final int givenToughness;

    public MagicEquipTargetPicker(final MagicPermanent equipment) {
        final MagicPowerToughness givenPT = new MagicPowerToughness(0,0);
        final MagicPermanent.AbilityRecorder recorder = new MagicPermanent.AbilityRecorder();
        // determine given ability and given pt of equipment from list of static abilities
        for (final MagicStatic mstatic : equipment.getStatics()) {
            mstatic.modAbilityFlags(equipment, recorder);
            mstatic.modPowerToughness(equipment, MagicPermanent.NONE, givenPT);
        }
        givenAbilityFlags = recorder.getAbilityFlags();
        givenPower = givenPT.power();
        givenToughness = givenPT.toughness();
    }

    @Override
    protected int getTargetScore(final MagicGame game,final MagicPlayer player,final MagicPermanent permanent) {
        // penalty when already equipped
        int penalty = permanent.isEquipped() ? 3 : 0;

        // penalty when there is an overlap between abilities
        if (!givenAbilityFlags.isDisjoint(permanent.getAbilityFlags())) {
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
