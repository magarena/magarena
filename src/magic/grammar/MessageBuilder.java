package magic.grammar;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;

import magic.model.choice.MagicChoice;
import magic.model.choice.MagicTargetChoice;
import magic.model.event.MagicRuleEventAction;

/**
 * Writes what is shown for an effect, such as "PN may$ draw a card." for "You may draw a card."
 * <p>
 * It has PN for the player, SN for the source, RN for what caused the trigger and $ after what is chosen, which are
 * replaced by names during the game, see MagicMessage. Groovy scripts have texts like this as well.
 */
final class MessageBuilder {

    /** Who does what the next verb says. */
    private enum Subject {
        /** nobody yet, so that a verb is an instruction for the player */
        None,
        Player,
        Other
    }

    /** Instructions that are shown as something that the player does. Others, such as "Destroy", stay as they are. */
    private static final Set<String> PLAYER_DOES = words("create", "discard", "draw", "put", "reveal", "sacrifice", "search", "shuffle");
    /** These have the player in front of them only if the sentence does not have one yet. */
    private static final Set<String> CONTINUES = words("discard", "reveal");
    /** What can follow "you" if it is the one who does something. The past and "can" are the same for PN. */
    private static final Set<String> VERBS = words(
        "become", "cast", "control", "create", "discard", "do", "don't", "draw", "gain", "get", "have", "lose", "own", "pay", "put", "reveal",
        "sacrifice", "search", "shuffle", "take", "win"
    );
    /** A verb after one of these starts another part of the sentence. */
    private static final Set<String> SEPARATORS = words(".", ",", "then", "and", "\u2014", "(1)", "(2)", "(3)", "(4)");

    private final StringBuilder message = new StringBuilder();
    private final String target;
    /** what a rider has in place of its target */
    private final Deque<String> mentioned = new ArrayDeque<>();

    private Subject subject = Subject.None;
    private boolean isMay;
    private boolean isTargetShown;
    /** from "if" up to the comma, after which another part of the sentence starts */
    private boolean isCondition;
    /** how many verbs are still to come in "you both own and control" */
    private int verbsOfBoth;
    private String previous = ".";

    private MessageBuilder(final MagicChoice choice) {
        final MagicTargetChoice targetChoice = choice.getTargetChoice();
        target = targetChoice.isValid() ? targetChoice.getTargetDescription() : null;
    }

    private static Set<String> words(final String... words) {
        return new HashSet<>(Arrays.asList(words));
    }

    /**
     * The text for a sentence, which can have a cost and be optional.
     *
     * @param parts the text of the sentence and of each rider, in which asterisks are around what is the target
     */
    static String build(final ParseTree sentence, final MagicChoice choice, final String[] parts, final List<ParseTree> riders) {
        final MessageBuilder builder = new MessageBuilder(choice);
        final ParseTree main = sentence.child("main");
        builder.addSentence(isAsked(main) ? main : sentence);
        for (int i = 0; i < riders.size(); i++) {
            builder.addRider(parts[i + 1], riders.get(i));
        }
        return builder.finish(choice);
    }

    /** The text for an effect that is only part of a sentence. */
    static String build(final ParseTree effect, final MagicChoice choice) {
        final MessageBuilder builder = new MessageBuilder(choice);
        builder.addSentence(effect);
        return builder.finish(choice);
    }

    private String finish(final MagicChoice choice) {
        String text = MagicRuleEventAction.capitalize(message.toString());
        if (target == null && choice.isValid() && text.endsWith(".")) {
            text = text.substring(0, text.length() - 1) + "$.";
        }
        return text;
    }

    /** True if the player is asked first. The condition is not shown as it is true by then. */
    private static boolean isAsked(final ParseTree main) {
        return main.getLabel() == MagicRuleEventAction.OptionalEffect
            || main.getLabel() == MagicRuleEventAction.MayPayEffect
            || main.getLabel() == MagicRuleEventAction.MayPayPenalty
            || main.getLabel() == MagicRuleEventAction.UnlessYou;
    }

    private void addSentence(final ParseTree sentence) {
        if (isAsked(sentence)) {
            addAsked(sentence);
        } else {
            add(sentence);
        }
    }

    private void addAsked(final ParseTree main) {
        message.append("PN may$ ");
        subject = Subject.Player;
        isMay = true;
        previous = "may";
        final ParseTree cost = main.child("cost");
        if (cost != null) {
            add(cost.child("cost") == null ? cost : cost.child("cost"));
            message.append(main.getLabel() == MagicRuleEventAction.MayPayEffect ? ". If PN does, " : ". If PN doesn't, ");
            subject = Subject.None;
            isMay = false;
            previous = ",";
        }
        final int start = message.length();
        add(main.child("wordrun") != null ? main.child("wordrun") : main.child("effect"));
        if (main.getLabel() == MagicRuleEventAction.UnlessYou) {
            // it was at the start of the sentence
            if (Character.isLowerCase(message.charAt(start + 1))) {
                message.setCharAt(start, Character.toLowerCase(message.charAt(start)));
            }
            message.append('.');
        }
    }

    /** The word in front of the rider is not part of its tree. */
    private void addRider(final String part, final ParseTree rider) {
        message.append(' ');
        final Matcher starred = MagicRuleEventAction.TARGET_REFERENCE.matcher(part);
        while (starred.find()) {
            mentioned.add(starred.group(1));
        }
        final Matcher word = MagicRuleEventAction.BEFORE_RIDER.matcher(part);
        if (previous.equals(".")) {
            startSentence();
        }
        if (word.find()) {
            message.append(word.group().replaceFirst("^If you do,", "If PN does,"));
            if (word.group().startsWith("If")) {
                subject = Subject.None;
            }
            previous = "then";
        }
        add(rider);
        mentioned.clear();
    }

    private void startSentence() {
        subject = Subject.None;
        isMay = false;
        isCondition = false;
        verbsOfBoth = 0;
    }

    private void add(final ParseTree tree) {
        final int start = message.length();
        final List<ParseTree> children = tree.getChildren();
        if (children.isEmpty()) {
            addWord(tree.getText(), tree.getSymbol(), tree.getTokens().getNext(tree.getTo()));
        } else {
            for (int i = 0; i < children.size(); i++) {
                final ParseTree child = children.get(i);
                if (i > 0) {
                    message.append(tree.getTokens().getSpace(child.getFrom()));
                }
                if (isMentioned(children, i)) {
                    final String word = children.get(i + 1).getText();
                    addWord(mentioned.remove() + word.replaceFirst("(?i)^(permanent|player)", ""), "", "");
                    i++;
                } else {
                    add(child);
                }
            }
        }
        if (tree.getLabel() instanceof EffectBuilder.Target && tree.getLabel() != EffectBuilder.Target.PN) {
            subject = Subject.Other;
        }
        if (target != null && !isTargetShown && isTarget(tree.getText()) && message.length() > start) {
            message.append('$');
            isTargetShown = true;
        }
    }

    private boolean isMentioned(final List<ParseTree> children, final int i) {
        return !mentioned.isEmpty() && i + 1 < children.size() && children.get(i).getText().equalsIgnoreCase("target");
    }

    private boolean isTarget(final String text) {
        return text.equalsIgnoreCase(target) || text.equalsIgnoreCase(target + "'s");
    }

    private void addWord(final String text, final String symbol, final String next) {
        final String word = text.toLowerCase(Locale.ENGLISH);
        if (word.startsWith("\"")) {
            // an ability is shown as it is on a card
            message.append(text);
        } else if (word.equals("you")) {
            message.append("PN");
        } else if (word.equals("you're")) {
            message.append("PN is");
        } else if (word.equals("your")) {
            final boolean isOwn = previous.equals("search") || previous.equals("shuffle") || isMay && next.equals("hand");
            message.append(isOwn ? "his or her" : "PN's");
        } else if (isVerbOfPlayer(word, symbol)) {
            addVerb(word);
        } else {
            message.append(text);
        }

        if (word.equals("one") && previous.equals("choose")) {
            message.append('$');
        }
        if (previous.equals("you") && word.equals("both")) {
            verbsOfBoth = 2;
        }
        if (previous.equals("you") && word.equals("may")) {
            isMay = true;
            subject = Subject.Player;
        }
        if (word.equals("if")) {
            isCondition = true;
        }
        if (word.equals(",") && isCondition) {
            isCondition = false;
            subject = Subject.None;
        }
        // the period of an ability in quotes is also that of the sentence
        final boolean isEnd = word.equals(".") || word.endsWith(".\"");
        if (isEnd) {
            startSentence();
        }
        previous = isEnd ? "." : word;
    }

    private boolean isAfterYou() {
        return previous.equals("you") || verbsOfBoth > 0;
    }

    private boolean isVerbOfPlayer(final String word, final String symbol) {
        if (isAfterYou()) {
            return VERBS.contains(word);
        }
        if (symbol.startsWith("<")) {
            // either form of the verb, which can be about someone else
            return subject != Subject.Other && PLAYER_DOES.contains(word);
        }
        return PLAYER_DOES.contains(word) && (SEPARATORS.contains(previous) || previous.equals("may") && isMay);
    }

    private void addVerb(final String word) {
        if (isAfterYou()) {
            verbsOfBoth = Math.max(0, verbsOfBoth - 1);
            message.append(thirdPerson(word));
        } else if (isMay) {
            message.append(word);
        } else {
            message.append(CONTINUES.contains(word) && subject == Subject.Player ? "" : "PN ").append(thirdPerson(word));
        }
        subject = Subject.Player;
    }

    private static String thirdPerson(final String verb) {
        switch (verb) {
            case "have": return "has";
            case "do": return "does";
            case "don't": return "doesn't";
            default: return verb.endsWith("search") ? verb + "es" : verb + "s";
        }
    }
}
