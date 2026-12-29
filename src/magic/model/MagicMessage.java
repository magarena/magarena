package magic.model;

import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import magic.model.choice.MagicCardChoiceResult;
import magic.model.phase.MagicPhaseType;
import magic.model.stack.MagicCardOnStack;

public class MagicMessage {

    public static final char CARD_ID_DELIMITER = '~';
    // also in the name of what is face down, which only has it in the real game and not in a copy
    private static final Pattern IDS = Pattern.compile(CARD_ID_DELIMITER + "-?\\d+(?=>)|Permanent #\\d+|(?<=creature spell) #\\d+");

    private final DuelPlayerConfig playerConfig;
    private final int playerIndex;
    private final int life;
    private final int turn;
    private final MagicPhaseType phaseType;
    private final String text;

    MagicMessage(final MagicGame game, final MagicPlayer player, final String text) {
        this.playerIndex = player.getIndex();
        this.playerConfig = player.getConfig();
        this.life = player.getLife();
        this.turn = game.getTurn();
        this.phaseType = game.getPhase().getType();
        this.text = text;
    }

    public int getPlayerIndex() {
        return playerIndex;
    }

    public DuelPlayerConfig getPlayerConfig() {
        return playerConfig;
    }

    public int getLife() {
        return life;
    }

    public int getTurn() {
        return turn;
    }

    public MagicPhaseType getPhaseType() {
        return phaseType;
    }

    public String getText() {
        return text;
    }

    static void addNames(final StringBuilder builder, final Collection<String> names) {
        if (!names.isEmpty()) {
            boolean first = true;
            boolean next;
            final Iterator<String> iterator = names.iterator();
            do {
                final String name = iterator.next();
                next = iterator.hasNext();
                if (first) {
                    first = false;
                } else if (next) {
                    builder.append(", ");
                } else {
                    builder.append(" and ");
                }
                builder.append(name);
            } while (next);
        }
    }

    private static Pattern replaceNameRegex = Pattern.compile("PN|SN|RN|\\bX\\b" + ARG.EVENQUOTES);

    public static String replaceName(final String sourceText, final Object source, final Object player, final Object ref) {
        StringBuffer result = null;
        Matcher matcher = replaceNameRegex.matcher(sourceText);
        while (matcher.find()) {
            if (result == null) result = new StringBuffer(sourceText.length() + 128);
            String replacement;
            switch (matcher.group().charAt(0)) {
                // This relies on the first letter of what could pass through the regex
                // uniquely identifying the replacement.
                case 'P': // "PN"
                    replacement = player.toString();
                    break;
                case 'S': // "SN"
                    replacement = getCardToken(source);
                    break;
                case 'R': // "RN"
                    replacement = getCardToken(ref);
                    break;
                case 'X': // "\\bX\\b" + ARG.EVENQUOTES
                    replacement = getXCost(sourceText, ref);
                    break;
                default:
                    throw new IllegalArgumentException("No replacement for " + matcher.group());
            }
            matcher.appendReplacement(result, replacement);
        }
        if (result == null) return sourceText;
        matcher.appendTail(result);
        return result.toString();
    }

    public static String replaceChoices(final String sourceText, final Object[] choices) {

        String result = sourceText;

        for (int idx = 0; result.indexOf('$') >= 0; idx++) {

            final String choice = (idx < choices.length && choices[idx] != null)
                ? getCardToken(choices[idx])
                : "";

            final String replacement = !choice.isEmpty() ? " (" + choice + ")" : "";
            result = result.replaceFirst("\\$", replacement);
        }
        return result;
    }

    private static String getXCost(final String sourceText, final Object obj) {
        if (obj instanceof MagicPayedCost cost && !sourceText.contains("where X")) {
            return "X (" + cost.getX() + ")";
        } else {
            return "X";
        }
    }

    public static String format(final String template, final Object... args) {
        final Object[] strings = Arrays.stream(args).map(o -> getCardToken(o)).toArray();
        return String.format(template, strings);
    }

    public static String getCardToken(final Object obj) {

        if (obj == null) {
            return "";
        }

        if (obj instanceof MagicCard card) {
            return "<" + card.getName() + CARD_ID_DELIMITER + card.getId() + ">";
        }

        if (obj instanceof MagicPermanent card) {
            return "<" + card.getName() + CARD_ID_DELIMITER + card.getCard().getId() + ">";
        }

        if (obj instanceof MagicCardOnStack card) {
            return "<" + card.getName() + CARD_ID_DELIMITER + card.getCard().getId() + ">";
        }

        if (obj instanceof MagicCardChoiceResult cards) {
            return getTokenizedCardNames(cards);
        }

        // Please do not remove, thanks ~ lodici.
        // System.err.printf("getCardToken() : %s (%s)\n", obj.toString(), obj.getClass());

        return obj.toString();

    }

    /**
     * Of the text without the ids of cards. These are for the user interface to show the card, and are not always the same
     * in the same state.
     */
    public static int getHashCode(final String text) {
        final boolean hasIds = text.indexOf(CARD_ID_DELIMITER) >= 0 || text.indexOf('#') >= 0;
        return (hasIds ? IDS.matcher(text).replaceAll("") : text).hashCode();
    }

    public static String getCardToken(final String name, final MagicCard card) {
        return "<" + name + CARD_ID_DELIMITER + card.getId() + ">";
    }

    public static String getTokenizedCardNames(final Collection<MagicCard> cards) {
        return cards.stream()
            .map(card -> MagicMessage.getCardToken(card))
            .sorted()
            .collect(Collectors.joining(", "));
    }

}
