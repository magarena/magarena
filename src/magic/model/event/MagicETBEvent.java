package magic.model.event;

import java.util.function.Function;

import magic.model.MagicCardDefinition;
import magic.model.MagicChangeCardDefinition;
import magic.model.MagicGame;
import magic.model.MagicMessage;
import magic.model.MagicPayedCost;
import magic.model.action.EnterAsCopyAction;
import magic.model.action.MagicPlayMod;
import magic.model.action.PlayCardFromStackAction;
import magic.model.choice.MagicMayChoice;
import magic.model.choice.MagicTargetChoice;
import magic.model.condition.MagicCondition;
import magic.model.stack.MagicCardOnStack;
import magic.model.target.MagicCopyPermanentPicker;
import magic.model.target.MagicGraveyardTargetPicker;
import magic.model.target.MagicTarget;
import magic.model.target.MagicTargetFilter;
import magic.model.target.MagicTargetHint;
import magic.model.target.MagicTargetPicker;
import magic.model.target.MagicTargetType;

public abstract class MagicETBEvent implements MagicCardEvent,MagicEventAction,MagicChangeCardDefinition {

    @Override
    public void change(final MagicCardDefinition cdef) {
        cdef.setEvent(this);
    }

    public static MagicETBEvent copyOf(final String desc, final Function<String, MagicTargetFilter<MagicTarget>> toFilter) {
        final MagicTargetChoice choice = new MagicTargetChoice(MagicTargetHint.None, "a " + desc, toFilter);
        final MagicTargetPicker<?> targetPicker = choice.getTargetFilter().acceptType(MagicTargetType.Permanent) ?
            MagicCopyPermanentPicker.create() :
            MagicGraveyardTargetPicker.PutOntoBattlefield;
        return new MagicETBEvent() {
            @Override
            public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
                return new MagicEvent(
                    cardOnStack,
                    new MagicMayChoice(choice),
                    targetPicker,
                    this,
                    "PN may$ have SN enter the battlefield as a copy of any " + desc + "$."
                );
            }

            @Override
            public void executeEvent(final MagicGame game, final MagicEvent event) {
                if (event.isYes()) {
                    game.doAction(new EnterAsCopyAction(event.getCardOnStack(), event.getTarget()));
                } else {
                    game.logAppendMessage(event.getPlayer(), "Put ${event.getCardOnStack()} onto the battlefield.");
                    game.doAction(new PlayCardFromStackAction(
                        event.getCardOnStack()
                    ));
                }
            }
        };
    }

    public static MagicETBEvent tappedUnless(final MagicCondition condition) {
        return new MagicETBEvent() {
            @Override
            public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
                return new MagicEvent(
                    cardOnStack,
                    this,
                    condition.accept(cardOnStack) ?
                        "Put SN onto the battlefield tapped." :
                        "Put SN onto the battlefield."
                );
            }

            @Override
            public void executeEvent(final MagicGame game, final MagicEvent event) {
                if (condition.accept(event)) {
                    game.doAction(new PlayCardFromStackAction(
                        event.getCardOnStack(),
                        MagicPlayMod.TAPPED
                    ));
                } else {
                    game.doAction(new PlayCardFromStackAction(
                        event.getCardOnStack()
                    ));
                }
            }
        };
    }

    public static MagicETBEvent tappedUnless(final String cost) {
        return tappedUnless(cost, new MagicRegularCostEvent(cost));
    }

    public static MagicETBEvent tappedUnless(final String cost, final MagicMatchedCostEvent costFact) {
        return new MagicETBEvent() {
            @Override
            public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
                return new MagicEvent(
                    cardOnStack,
                    new MagicMayChoice(MagicRuleEventAction.capitalize(cost) + "?"),
                    this,
                    "PN may$ " + cost + ". If PN doesn't, SN enters the battlefield tapped."
                );
            }

            @Override
            public void executeEvent(final MagicGame game, final MagicEvent event) {
                final MagicEvent costEvent = costFact.getEvent(event.getSource());
                if (event.isYes() && costEvent.isSatisfied()) {
                    game.addEvent(costEvent);
                    game.doAction(new PlayCardFromStackAction(
                        event.getCardOnStack()
                    ));
                    game.logAppendMessage(
                        event.getPlayer(),
                        "Put " + MagicMessage.getCardToken(event.getSource()) + " on the battlefield."
                    );
                } else {
                    game.doAction(new PlayCardFromStackAction(
                        event.getCardOnStack(),
                        MagicPlayMod.TAPPED
                    ));
                    game.logAppendMessage(
                        event.getPlayer(),
                        "Put " + MagicMessage.getCardToken(event.getSource()) + " on the battlefield tapped."
                    );
                }
            }
        };
    }
}
