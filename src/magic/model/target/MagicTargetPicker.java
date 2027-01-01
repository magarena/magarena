package magic.model.target;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.ValueHash;
import magic.model.event.MagicEvent;

public abstract class MagicTargetPicker<T> {

    /** Is of all that it keeps, as it can be made during the game and is part of the state id of an event. */
    @Override
    public int hashCode() {
        return ValueHash.of(this);
    }

    /** The picker for an event, another one if it depends on the event, as this one is shared by all copies of the game. */
    protected MagicTargetPicker<T> forEvent(final MagicEvent event) {
        return this;
    }

    protected abstract int getTargetScore(final MagicGame game,final MagicPlayer event,final T target);

    public Collection<T> pickTargets(final MagicGame game,final MagicEvent event,final Collection<T> options) {
        if (options.size()<2) {
            return options;
        }

        T bestTarget=options.iterator().next();
        int bestScore=Integer.MIN_VALUE;
        final MagicTargetPicker<T> picker=forEvent(event);
        for (final T target : options) {
            final int score=picker.getTargetScore(game,event.getPlayer(),target);
            if (score>bestScore) {
                bestTarget=target;
                bestScore=score;
            }
        }

        return Collections.singletonList(bestTarget);
    }

    /**
     * Apart from MagicTargetPicker, as that would make its subclasses when it is initialized. Two threads, one that starts with
     * a subclass and one that starts with MagicTargetPicker, would then wait for each other forever.
     */
    private static final class Registry {
        private static final Map<String, MagicTargetPicker<MagicPermanent>> factory =
                new HashMap<>();

        static {
            factory.put("pump", MagicPumpTargetPicker.create());
            factory.put("weaken", new MagicWeakenTargetPicker(0,0));
            factory.put("flying", MagicFlyingTargetPicker.create());
            factory.put("lifelink", MagicLifelinkTargetPicker.create());
            factory.put("copy", MagicCopyPermanentPicker.create());
            factory.put("haste", MagicHasteTargetPicker.create());
            factory.put("trample", MagicTrampleTargetPicker.create());
            factory.put("unblockable", MagicUnblockableTargetPicker.create());
            factory.put("first strike", MagicFirstStrikeTargetPicker.create());
            factory.put("sacrifice", MagicSacrificeTargetPicker.create());
            factory.put("destroy", MagicDestroyTargetPicker.Destroy);
            factory.put("destroy no regen", MagicDestroyTargetPicker.DestroyNoRegen);
            factory.put("shroud", MagicShroudTargetPicker.create());
            factory.put("can't attack or block", new MagicNoCombatTargetPicker(true,true,true));
            factory.put("can't attack", new MagicNoCombatTargetPicker(true,false,true));
            factory.put("can't block", new MagicNoCombatTargetPicker(false,true,true));
            factory.put("defender", new MagicNoCombatTargetPicker(true,false,true));
            factory.put("tap", new MagicNoCombatTargetPicker(true,true,false));
            factory.put("untap", MagicTapTargetPicker.Untap);
            factory.put("indestructible", MagicIndestructibleTargetPicker.create());
            factory.put("must attack", MagicMustAttackTargetPicker.create());
            factory.put("lose flying", MagicLoseFlyingTargetPicker.create());
            factory.put("gain control", MagicExileTargetPicker.create());
            factory.put("exile", MagicExileTargetPicker.create());
            factory.put("bounce", MagicBouncePermanentPicker.create());
            factory.put("power", MagicPowerTargetPicker.create());
            factory.put("toughness", MagicToughnessTargetPicker.create());
            factory.put("default", MagicDefaultPermanentTargetPicker.create());
            factory.put("regen", MagicRegenerateTargetPicker.create());
        }
    }

    public MagicTargetPicker<MagicPermanent> create(final String arg) {
        throw new UnsupportedOperationException();
    }

    public static MagicTargetPicker<MagicPermanent> build(final String arg) {
        if (Registry.factory.containsKey(arg)) {
            return Registry.factory.get(arg);
        } else {
            final String[] args = arg.split(" ", 2);
            return Registry.factory.get(args[0]).create(args[1]);
        }
    }

    public static void register(final String key, final MagicTargetPicker<MagicPermanent> tp) {
        Registry.factory.put(key, tp);
    }
}
