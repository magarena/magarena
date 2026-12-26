package magic.model.event;

import magic.model.MagicGame;
import magic.model.MagicPermanent;
import magic.model.MagicPermanentList;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.action.AddStaticAction;
import magic.model.choice.MagicColorChoice;
import magic.model.mstatic.MagicStatic;

public class MagicBecomesChosenBasicLand extends MagicEvent {

    private static final MagicEventAction action = (final MagicGame game, final MagicEvent event) -> {
        for (final MagicPermanent it : event.getRefPermanentList()) {
            game.doAction(new AddStaticAction(it, MagicStatic.BecomesBasicLand(event.getChosenColor().getLandSubType(), MagicStatic.UntilEOT)));
        }
    };

    public MagicBecomesChosenBasicLand(final MagicSource source, final MagicPlayer player, final MagicPermanentList permanentList) {
        super(
            source,
            player,
            MagicColorChoice.ALL_INSTANCE,
            permanentList,
            action,
            "Chosen type$."
        );
    }
}
