package magic.model.event;

import java.util.Collections;
import java.util.List;

import magic.grammar.RulesParser;
import magic.grammar.RulesText;
import magic.model.ARG;
import magic.model.MagicCardDefinition;
import magic.model.MagicChangeCardDefinition;
import magic.model.MagicGame;
import magic.model.MagicManaCost;
import magic.model.MagicPayedCost;
import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.action.AddStaticAction;
import magic.model.action.PutItemOnStackAction;
import magic.model.choice.MagicChoice;
import magic.model.condition.MagicCondition;
import magic.model.mstatic.MagicStatic;
import magic.model.stack.MagicAbilityOnStack;

public abstract class MagicPermanentActivation extends MagicActivation<MagicPermanent> implements MagicChangeCardDefinition {

    // made once, as a function has another hash code each time that it is made
    private final MagicEventAction PUT_ON_STACK = this::putOnStack;

    public MagicPermanentActivation(final MagicActivationHints hints, final String txt) {
        super(MagicActivation.NO_COND,hints,txt);
    }

    public MagicPermanentActivation(final MagicCondition[] conditions, final MagicActivationHints hints, final String txt) {
        super(conditions,hints,txt);
    }

    @Override
    public boolean usesStack() {
        return true;
    }

    @Override
    public MagicEvent getEvent(final MagicSource source) {
        return new MagicEvent(
            source,
            PUT_ON_STACK,
            "Play activated ability of SN."
        );
    }

    private final boolean canPayCosts(final MagicGame game, final MagicPermanent source) {
        for (final MagicEvent event : getCostEvent(source)) {
            if (!event.hasChoice()) {
                if (!event.isSatisfied()) {
                    return false;
                } else {
                    game.executeEvent(event, MagicEvent.NO_CHOICE_RESULTS);
                }
            }
        }
        for (final MagicEvent event : getCostEvent(source)) {
            if (event.hasChoice()) {
                if (!event.isSatisfied()) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public final boolean canPlay(final MagicGame game, final MagicPlayer player, final MagicPermanent source, final boolean useHints) {
        boolean canPlay = super.canPlay(game, player, source, useHints);

        // check that choosing the first choice for each cost results in valid payment of all costs
        if (canPlay && source.producesMana()) {
            game.snapshot();
            canPlay = canPayCosts(game, source);
            game.restore();
        }

        return canPlay;
    }

    private void putOnStack(final MagicGame game, final MagicEvent event) {
        final MagicPermanent permanent = event.getPermanent();
        final MagicAbilityOnStack abilityOnStack = new MagicAbilityOnStack(
            this,
            permanent,
            game.getPayedCost()
        );
        game.doAction(new PutItemOnStackAction(abilityOnStack));
    }

    @Override
    public final MagicChoice getChoice(final MagicPermanent source) {
        return getPermanentEvent(source,MagicPayedCost.NO_COST).getChoice();
    }

    @Override
    public abstract Iterable<? extends MagicEvent> getCostEvent(final MagicPermanent source);

    public abstract MagicEvent getPermanentEvent(final MagicPermanent source,final MagicPayedCost payedCost);

    @Override
    public void executeEvent(final MagicGame game, final MagicEvent event) {
        throw new RuntimeException(getClass() + " did not override executeEvent");
    }

    @Override
    public void change(final MagicCardDefinition cdef) {
        cdef.addAct(this);
    }

    public static MagicPermanentActivation create(final String act) {
        return create(RulesText.parser(), act);
    }

    public static MagicPermanentActivation create(final RulesParser parser, final String act) {
        final String[] token = act.split(ARG.COLON, 2);

        // build the actual costs
        final String costs = token[0];
        final List<MagicMatchedCostEvent> matchedCostEvents = parser.costs(costs);
        assert matchedCostEvents.size() > 0;

        // add restriction as a MagicMatchedCostEvent
        final String[] part = token[1].split(ActivationRestriction);
        for (int i = 1; i < part.length; i++) {
            matchedCostEvents.addAll(parser.restrictions(part[i]));
        }

        // parse the effect
        final String rule = part[0];
        return create(matchedCostEvents, parser.effect(rule));
    }

    /** The costs include any restrictions. */
    public static MagicPermanentActivation create(
        final List<MagicMatchedCostEvent> matchedCostEvents,
        final MagicSourceEvent sourceEvent
    ) {
        boolean isIndependent = sourceEvent.isIndependent();
        for (final MagicMatchedCostEvent matched : matchedCostEvents) {
            isIndependent &= matched.isIndependent();
        }

        return new MagicPermanentActivation(
            sourceEvent.getConditions(),
            new MagicActivationHints(
                sourceEvent.getTiming(),
                isIndependent
            ),
            sourceEvent.getName()
        ) {
            @Override
            public Iterable<? extends MagicEvent> getCostEvent(final MagicPermanent source) {
                return MagicMatchedCostEvent.getCostEvent(matchedCostEvents, source);
            }

            @Override
            public MagicEvent getPermanentEvent(final MagicPermanent source, final MagicPayedCost payedCost) {
                return sourceEvent.getEvent(source, payedCost);
            }
        };
    }

    public static final MagicPermanentActivation SwitchPT(final MagicManaCost cost) {
        return new MagicPermanentActivation(
            new MagicActivationHints(MagicTiming.Pump),
            "Switch"
        ) {
            @Override
            public Iterable<? extends MagicEvent> getCostEvent(final MagicPermanent source) {
                return Collections.singletonList(new MagicPayManaCostEvent(source, cost));
            }
            @Override
            public MagicEvent getPermanentEvent(final MagicPermanent source,final MagicPayedCost payedCost) {
                return new MagicEvent(
                    source,
                    this,
                    "Switch SN's power and toughness until end of turn."
                );
            }
            @Override
            public void executeEvent(final MagicGame game, final MagicEvent event) {
                game.doAction(new AddStaticAction(event.getPermanent(), MagicStatic.SwitchPT));
            }
        };
    }
}
