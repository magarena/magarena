package magic.grammar;

import magic.model.MagicAbilityList;
import magic.model.RuleMatch;
import magic.model.event.MagicSourceEvent;

/** Arguments found by the grammar, which also reads the effects and abilities in them. */
interface GrammarMatch extends RuleMatch {

    @Override
    default MagicSourceEvent createEffect(final String text) {
        return EffectBuilder.buildOrThrow(text);
    }

    @Override
    default MagicAbilityList createAbilities(final String text) {
        return GrantedBuilder.buildOrThrow(text);
    }
}
