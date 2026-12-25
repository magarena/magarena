package magic.model.event;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import magic.model.MagicCopyable;
import magic.model.MagicPlayer;
import magic.model.MagicSource;

public interface MagicEventFactory {

    boolean accept(final MagicSource source, final MagicEvent ev);
    MagicEvent getEvent(final MagicSource source, final MagicPlayer player, final MagicCopyable ref);

    default MagicEvent getTriggerEvent(final MagicSource source, final MagicPlayer player, final MagicCopyable ref) {
        final MagicEvent ev = getEvent(source, player, ref);
        return accept(source, ev) ? ev : MagicEvent.NONE;
    }
    default MagicEvent getTriggerEvent(final MagicSource source, final MagicCopyable ref) {
        final MagicEvent ev = getEvent(source, ref);
        return accept(source, ev) ? ev : MagicEvent.NONE;
    }
    default MagicEvent getTriggerEvent(final MagicSource source) {
        final MagicEvent ev = getEvent(source);
        return accept(source, ev) ? ev : MagicEvent.NONE;
    }
    default MagicEvent getEvent(final MagicSource source, final MagicCopyable ref) {
        return getEvent(source, source.getController(), ref);
    }
    default MagicEvent getEvent(final MagicSource source) {
        return getEvent(source, source.getController(), MagicEvent.NO_REF);
    }
    default MagicEvent getEvent(final MagicEvent event) {
        return getEvent(event.getSource(), event.getPlayer(), MagicEvent.NO_REF);
    }

    public static MagicEventFactory create(final String text, final Function<String, MagicSourceEvent> toEffect) {
        final List<String> versions = getVersions(text);
        return versions.size() == 1 ?
            toEffect.apply(text) :
            new MagicPlayerTriggerEvent(toEffect.apply(versions.get(0)), toEffect.apply(versions.get(1)));
    }

    /**
     * An effect that refers to what "that player" has is replaced by two, the first is
     * for when that player is you and the second for when it is an opponent.
     */
    public static List<String> getVersions(final String text) {
        if (text.contains("that player controls")) {
            return Arrays.asList(
                text.replace("that player controls", "you control"),
                text.replace("that player controls", "an opponent controls")
            );
        } else if (text.contains("that player's graveyard")) {
            return Arrays.asList(
                text.replace("that player's graveyard", "your graveyard"),
                text.replace("that player's graveyard", "an opponent's graveyard")
            );
        } else {
            return Collections.singletonList(text);
        }
    }
}
