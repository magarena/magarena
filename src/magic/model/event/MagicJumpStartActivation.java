package magic.model.event;

import java.util.Arrays;

import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicSource;
import magic.model.action.MagicPlayMod;

public class MagicJumpStartActivation extends MagicGraveyardCastActivation {

    public MagicJumpStartActivation(final MagicCardDefinition cdef) {
        super(
            MagicHandCastActivation.CARD_CONDITION,
            cdef.getActivationHints(),
            "Jump-start"
        );
    }

    @Override
    public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
        return Arrays.asList(
            new MagicPayManaCostEvent(source, source.getGameCost()),
            new MagicDiscardEvent(source)
        );
    }

    @Override
    public MagicEvent getEvent(final MagicSource source) {
        return new MagicEvent(
            source,
            this,
            "Jump-start SN."
        );
    }

    @Override
    public void executeEvent(final MagicGame game, final MagicEvent event) {
        // all costs are paid already
        game.addEvent(new MagicPutCardOnStackEvent(
            event.getCard(),
            event.getPlayer(),
            MagicLocationType.Graveyard,
            MagicLocationType.Exile,
            MagicPlayMod.NONE
        ));
    }
}
