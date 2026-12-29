package magic.model.target;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import magic.model.MagicCard;
import magic.model.MagicGame;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.ValueHash;
import magic.model.event.MagicEvent;

public abstract class MagicTargetFilterImpl implements MagicTargetFilter<MagicTarget> {

    /** Is of all that it keeps, as it can be made during the game and is part of the state id of a choice. */
    @Override
    public int hashCode() {
        return ValueHash.of(this);
    }

    @Override
    public List<MagicTarget> filter(final MagicSource source) {
        return filter(source, source.getController(), MagicTargetHint.None);
    }

    @Override
    public List<MagicTarget> filter(final MagicPlayer player) {
        return filter(MagicSource.NONE, player, MagicTargetHint.None);
    }

    @Override
    public List<MagicTarget> filter(final MagicEvent event) {
        return filter(event.getSource(), event.getPlayer(), MagicTargetHint.None);
    }

    @Override
    public List<MagicTarget> filter(final MagicSource source, final MagicPlayer player, final MagicTargetHint targetHint) {
        final MagicGame game = player.getGame();
        final List<MagicTarget> targets= new ArrayList<>();

        // Players
        if (acceptType(MagicTargetType.Player)) {
            for (final MagicPlayer targetPlayer : game.getPlayers()) {
                if (accept(source,player,targetPlayer) &&
                    targetHint.accept(player,targetPlayer)) {
                    targets.add(targetPlayer);
                }
            }
        }

        // Permanents
        if (acceptType(MagicTargetType.Permanent)) {
            for (final MagicPlayer controller : game.getPlayers()) {
                targets.addAll(controller.getPermanents().stream().filter(targetPermanent -> accept(source, player, targetPermanent) &&
                    targetHint.accept(player, targetPermanent)).collect(Collectors.toList()));
            }
        }

        // Items on stack
        if (acceptType(MagicTargetType.Stack)) {
            targets.addAll(game.getStack().stream().filter(targetItemOnStack -> accept(source, player, targetItemOnStack) &&
                targetHint.accept(player, targetItemOnStack)).collect(Collectors.toList()));
        }

        // Cards in graveyard
        if (acceptType(MagicTargetType.Graveyard)) {
            addCards(source, player, player.getGraveyard(), targets, false);
        }

        // Cards in opponent's graveyard
        if (acceptType(MagicTargetType.OpponentsGraveyard)) {
            addCards(source, player, player.getOpponent().getGraveyard(), targets, false);
        }

        // Cards in opponent's exile
        if (acceptType(MagicTargetType.OpponentsExile)) {
            addCards(source, player, player.getOpponent().getExile(), targets, false);
        }

        // Cards in hand
        if (acceptType(MagicTargetType.Hand)) {
            addCards(source, player, player.getHand(), targets, false);
        }

        // Cards in library
        if (acceptType(MagicTargetType.Library)) {
            addCards(source, player, player.getLibrary(), targets, true);
        }

        return targets;
    }

    private void addCards(
        final MagicSource source,
        final MagicPlayer player,
        final List<MagicCard> cards,
        final List<MagicTarget> targets,
        final boolean isLibrary
    ) {
        for (final MagicCard card : cards) {
            if (MagicCardFilterImpl.acceptsKnown(this, source, player, card, isLibrary)) {
                targets.add(card);
            }
        }
    }
}
