package magic.model.event;

import java.util.List;

import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicSource;
import magic.model.action.MagicPlayMod;

public class MagicFlashbackActivation extends MagicGraveyardCastActivation {

    private final List<MagicMatchedCostEvent> matchedCostEvents;

    public MagicFlashbackActivation(final MagicCardDefinition cdef, final List<MagicMatchedCostEvent> aMatchedCostEvents) {
        super(
            MagicHandCastActivation.CARD_CONDITION,
            cdef.getActivationHints(),
            "Flashback"
        );
        matchedCostEvents = aMatchedCostEvents;
    }

    @Override
    public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
        return MagicMatchedCostEvent.getCostEvent(matchedCostEvents, source);
    }

    @Override
    public MagicEvent getEvent(final MagicSource source) {
        return new MagicEvent(
            source,
            this,
            "Flashback SN."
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
