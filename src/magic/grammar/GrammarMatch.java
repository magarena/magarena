package magic.grammar;

import magic.model.RuleMatch;
import magic.model.event.MagicSourceEvent;

/** Arguments found by the grammar, which also reads the effects in them. */
interface GrammarMatch extends RuleMatch {

    @Override
    default MagicSourceEvent createEffect(final String text) {
        return EffectBuilder.buildOrThrow(text);
    }
}
