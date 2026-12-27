package magic.grammar;

import java.util.function.Predicate;

import magic.model.MagicPermanent;
import magic.model.MagicPlayer;
import magic.model.MagicSource;
import magic.model.target.MagicTarget;

/** What a text says about a permanent, card or spell, as seen by a source and its player. */
interface Description {

    boolean fits(MagicSource source, MagicPlayer player, MagicTarget target);

    static Description of(final Predicate<MagicTarget> test) {
        return (source, player, target) -> test.test(target);
    }

    static Description ofPermanent(final Predicate<MagicPermanent> test) {
        return (source, player, target) -> target instanceof MagicPermanent permanent && test.test(permanent);
    }

    default Description and(final Description other) {
        return (source, player, target) -> fits(source, player, target) && other.fits(source, player, target);
    }

    default Description or(final Description other) {
        return (source, player, target) -> fits(source, player, target) || other.fits(source, player, target);
    }

    default Description not() {
        return (source, player, target) -> !fits(source, player, target);
    }
}
