package magic.model.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import magic.model.MagicAmount;
import magic.model.MagicCard;
import magic.model.MagicCardDefinition;
import magic.model.MagicChangeCardDefinition;
import magic.model.MagicGame;
import magic.model.MagicLocationType;
import magic.model.MagicManaCost;
import magic.model.MagicPayedCost;
import magic.model.MagicPermanent;
import magic.model.MagicSource;
import magic.model.ValueHash;
import magic.model.action.PlayCardAction;
import magic.model.action.PutItemOnStackAction;
import magic.model.action.RemoveCardAction;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.stack.MagicCardOnStack;
import magic.model.target.MagicTargetFilter;

public class MagicHandCastActivation extends MagicActivation<MagicCard> implements MagicChangeCardDefinition, MagicCardEvent {

    public static final MagicCondition[] CARD_CONDITION = new MagicCondition[]{
        MagicCondition.CARD_CONDITION,
    };

    final boolean usesStack;

    public MagicHandCastActivation(final MagicCardDefinition cdef) {
        super(
            CARD_CONDITION,
            cdef.getActivationHints(),
            "Cast"
        );
        usesStack = cdef.usesStack();
    }

    protected MagicHandCastActivation(final MagicActivationHints hints, final String txt) {
        super(MagicActivation.NO_COND, hints, txt);
        usesStack = true;
    }

    protected MagicHandCastActivation(final MagicCondition[] conditions, final MagicActivationHints hints, final String txt) {
        super(conditions, hints, txt);
        usesStack = true;
    }

    @Override
    boolean usesStack() {
        return usesStack;
    }

    /** Always has what the card needs no matter how it is cast, so that a subclass can only change its own cost. */
    @Override
    public final Iterable<? extends MagicEvent> getCostEvent(final MagicCard source) {
        final List<MagicEvent> costEvent = new ArrayList<>();
        for (final MagicEvent event : getOwnCost(source)) {
            costEvent.add(event);
        }
        if (hasAdditionalCost()) {
            costEvent.addAll(source.getCardDefinition().getAdditionalCostEvent(source));
        }
        return costEvent;
    }

    /** The mana cost, or what is paid instead of it. */
    public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
        return source.getCardDefinition().getManaCostEvent(source);
    }

    /** False if the additional costs and restrictions of the card do not apply, as it is not cast as itself. */
    boolean hasAdditionalCost() {
        return true;
    }

    @Override
    public MagicEvent getEvent(final MagicSource source) {
        return new MagicEvent(
            source,
            EVENT_ACTION,
            "Play SN."
        );
    }

    private final MagicEventAction EVENT_ACTION = genPlayEventAction(MagicLocationType.OwnersHand);

    protected MagicEventAction genPlayEventAction(final MagicLocationType fromLocation) {
        return (final MagicGame game, final MagicEvent event) -> {
            final MagicCard card = event.getCard();
            if (card.getCardDefinition().isLand()) {
                game.incLandsPlayed();
            }

            game.doAction(new RemoveCardAction(card, fromLocation));

            if (usesStack) {
                final MagicCardOnStack cardOnStack=new MagicCardOnStack(
                    card,
                    MagicHandCastActivation.this,
                    game.getPayedCost()
                );
                cardOnStack.setFromLocation(fromLocation);
                game.doAction(new PutItemOnStackAction(cardOnStack));
            } else {
                game.doAction(new PlayCardAction(card,card.getController()));
            }
        };
    }

    @Override
    public void executeEvent(final MagicGame game, final MagicEvent event) {
        throw new RuntimeException(getClass() + " did not override executeEvent");
    }

    @Override
    public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
        return cardOnStack.getCardDefinition().getCardEvent().getEvent(cardOnStack, payedCost);
    }

    @Override
    MagicChoice getChoice(final MagicCard source) {
        final MagicCardOnStack cardOnStack=new MagicCardOnStack(source,this,MagicPayedCost.NO_COST);
        return cardOnStack.getEvent().getChoice();
    }

    @Override
    public void change(final MagicCardDefinition cdef) {
        cdef.addHandAct(this);
    }

    public static final MagicHandCastActivation create(
        final MagicCardDefinition cardDef,
        final List<MagicMatchedCostEvent> matchedCostEvents,
        final String name
    ) {
        return create(cardDef, CARD_CONDITION, matchedCostEvents, name);
    }

    public static final MagicHandCastActivation create(
        final MagicCardDefinition cardDef,
        final MagicCondition[] conds,
        final List<MagicMatchedCostEvent> matchedCostEvents,
        final String name
    ) {
        assert matchedCostEvents.size() > 0;

        return new MagicHandCastActivation(conds, cardDef.getActivationHints(), name) {
            @Override
            public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
                return MagicMatchedCostEvent.getCostEvent(matchedCostEvents, source);
            }
        };
    }

    public static final MagicHandCastActivation reduction(final MagicCardDefinition cardDef, final MagicAmount amount) {
        return new MagicHandCastActivation(CARD_CONDITION, cardDef.getActivationHints(), "Cast") {
            @Override
            public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
                return Collections.<MagicEvent>singletonList(
                    new MagicPayManaCostEvent(
                        source,
                        source.getGameCost().reduce(
                            amount.getPositiveAmount(source, source.getController())
                        )
                    )
                );
            }
            @Override
            public void change(final MagicCardDefinition cdef) {
                cdef.setHandAct(this);
            }
        };
    }

    public static final MagicHandCastActivation reduction(final MagicCardDefinition cardDef, final int amt, final MagicCondition cond) {
        return new MagicHandCastActivation(CARD_CONDITION, cardDef.getActivationHints(), "Cast") {
            @Override
            public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
                final int n = cond.accept(source) ? amt : 0;
                return Collections.<MagicEvent>singletonList(
                    new MagicPayManaCostEvent(
                        source,
                        source.getGameCost().reduce(n)
                    )
                );
            }
            @Override
            public void change(final MagicCardDefinition cdef) {
                cdef.setHandAct(this);
            }
        };
    }

    public static final MagicHandCastActivation affinity(final MagicCardDefinition cardDef, final MagicTargetFilter<MagicPermanent> filter) {
        return new MagicHandCastActivation(CARD_CONDITION, cardDef.getActivationHints(), "Cast") {
            @Override
            public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
                return Collections.<MagicEvent>singletonList(
                    new MagicPayManaCostEvent(
                        source,
                        source.getGameCost().reduce(
                            source.getController().getNrOfPermanents(filter)
                        )
                    )
                );
            }
            @Override
            public void change(final MagicCardDefinition cdef) {
                cdef.setHandAct(this);
            }
        };
    }

    public static final MagicHandCastActivation awaken(final MagicCardDefinition cardDef, final int n, final List<MagicMatchedCostEvent> matchedCostEvents) {
        assert matchedCostEvents.size() > 0;

        return new MagicHandCastActivation(CARD_CONDITION, cardDef.getActivationHints(), "Awaken") {
            @Override
            public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
                return MagicMatchedCostEvent.getCostEvent(matchedCostEvents, source);
            }
            @Override
            public MagicEvent getEvent(final MagicCardOnStack cardOnStack,final MagicPayedCost payedCost) {
                final MagicEvent ev = cardDef.getCardEvent().getEvent(cardOnStack, payedCost);

                return new MagicEvent(
                    ev.getSource(),
                    ev.getPlayer(),
                    ev.getChoice(),
                    ev.getTargetPicker(),
                    ev.getRef(),
                    new AwakenAction(ev.getEventAction(), n),
                    ev.getDescription() + " Awaken " + n + "."
                );
            }
        };
    }

    public static final MagicHandCastActivation emerge(final MagicCardDefinition cardDef, final MagicManaCost manaCost) {
        return new MagicHandCastActivation(CARD_CONDITION, cardDef.getActivationHints(), "Emerge") {
            @Override
            public Iterable<? extends MagicEvent> getOwnCost(final MagicCard source) {
                return Collections.<MagicEvent>singletonList(
                    new MagicEmergeCostEvent(
                        source,
                        manaCost
                    )
                );
            }
        };
    }

    private static final class AwakenAction implements MagicEventAction {
        private final MagicEventAction effect;
        private final int amount;

        AwakenAction(final MagicEventAction aEffect, final int aAmount) {
            effect = aEffect;
            amount = aAmount;
        }

        @Override
        public void executeEvent(final MagicGame game, final MagicEvent event) {
            effect.executeEvent(game, event);
            game.addEvent(new MagicAwakenEvent(event.getSource(), event.getPlayer(), amount));
        }

        @Override
        public int hashCode() {
            return ValueHash.of(this);
        }
    }
}
