package magic.model.target;

import java.util.ArrayList;
import java.util.List;

import magic.model.MagicGame;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.ValueHash;
import magic.model.event.MagicEvent;

public abstract class MagicPlayerFilterImpl implements MagicTargetFilter<MagicPlayer> {

    /** Is of all that it keeps, as it can be made during the game and is part of the state id of a choice. */
    @Override
    public int hashCode() {
        return ValueHash.ofKept(this);
    }

    @Override
    public List<MagicPlayer> filter(final MagicSource source) {
        return filter(source, source.getController(), MagicTargetHint.None);
    }

    @Override
    public List<MagicPlayer> filter(final MagicPlayer player) {
        return filter(MagicSource.NONE, player, MagicTargetHint.None);
    }

    @Override
    public List<MagicPlayer> filter(final MagicEvent event) {
        return filter(event.getSource(), event.getPlayer(), MagicTargetHint.None);
    }

    @Override
    public List<MagicPlayer> filter(final MagicSource source, final MagicPlayer player, final MagicTargetHint targetHint) {
        final MagicGame game = player.getGame();
        final List<MagicPlayer> targets= new ArrayList<>();

        // Players
        if (acceptType(MagicTargetType.Player)) {
            for (final MagicPlayer targetPlayer : game.getPlayers()) {
                if (accept(source,player,targetPlayer) &&
                    targetHint.accept(player,targetPlayer)) {
                    targets.add(targetPlayer);
                }
            }
        }

        return targets;
    }
    @Override
    public boolean acceptType(final MagicTargetType targetType) {
        return targetType==MagicTargetType.Player;
    }
}
