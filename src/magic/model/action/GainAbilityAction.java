package magic.model.action;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import magic.model.MagicAbility;
import magic.model.MagicAbilityList;
import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.ValueHash;
import magic.model.mstatic.MagicLayer;
import magic.model.mstatic.MagicStatic;

// Set an ability until end of turn.
public class GainAbilityAction extends MagicAction {

    private final MagicPermanent permanent;
    private final MagicAbilityList abilityList;
    private final boolean duration;

    public GainAbilityAction(final MagicPermanent permanent,final MagicAbilityList abilityList, final boolean duration) {
        this.permanent=permanent;
        this.abilityList=abilityList;
        this.duration=duration;
    }

    public GainAbilityAction(final MagicPermanent permanent,final Set<MagicAbility> abilities, final boolean duration) {
        this(permanent,MagicAbility.getAbilityList(abilities), duration);
    }

    public GainAbilityAction(final MagicPermanent permanent,final MagicAbilityList abilityList) {
        this(permanent,abilityList,MagicStatic.UntilEOT);
    }

    public GainAbilityAction(final MagicPermanent permanent,final List<MagicAbility> abilities) {
        this(permanent,EnumSet.copyOf(abilities),MagicStatic.UntilEOT);
    }

    public GainAbilityAction(final MagicPermanent permanent,final MagicAbility first, final MagicAbility ... rest) {
        this(permanent,MagicAbility.of(first,rest),MagicStatic.UntilEOT);
    }

    public GainAbilityAction(final MagicPermanent permanent,final MagicAbility ability,final boolean duration) {
        this(permanent,MagicAbility.of(ability),duration);
    }

    public GainAbilityAction(final MagicPermanent permanent,final MagicAbility ability) {
        this(permanent,MagicAbility.of(ability),MagicStatic.UntilEOT);
    }

    /** Keeps only what it depends on, which is what the id is made of. */
    private static MagicStatic give(final MagicAbilityList abilityList, final boolean duration) {
        return new MagicStatic(MagicLayer.Ability, duration) {
            @Override
            public int hashCode() {
                return ValueHash.of(this, isUntilEOT(), abilityList);
            }
            @Override
            public void modAbilityFlags(final MagicPermanent source, final MagicPermanent permanent, final Set<MagicAbility> flags) {
                abilityList.giveAbility(permanent, flags);
            }
        };
    }

    @Override
    public void doAction(final MagicGame game) {
        game.doAction(new AddStaticAction(permanent, give(abilityList, duration)));
    }

    @Override
    public void undoAction(final MagicGame game) {
    }

    @Override
    public String toString() {
        return super.toString() + " (" + permanent + "," + abilityList + ')';
    }
}
