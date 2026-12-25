package magic.grammar;

import magic.model.RuleMatch;
import magic.model.event.MagicSourceEvent;

/** Arguments found by the grammar, which also reads whatever else is described in them. */
interface GrammarMatch extends RuleMatch {

    @Override
    default RulesParser parser() {
        return RulesText.GRAMMAR;
    }

    /** the effect of the ability, null if there is none */
    ParseTree getEffect();

    /** An effect that is part of the ability has already been read. */
    @Override
    default MagicSourceEvent createEffect(final String text) {
        final ParseTree effect = getEffect();
        return effect != null && effect.getText().equals(text) ? EffectBuilder.build(effect) : parser().effect(text);
    }
}
