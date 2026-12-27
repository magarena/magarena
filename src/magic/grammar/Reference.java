package magic.grammar;

/** What text such as "that creature" says about whatever it refers to. */
enum Reference {
    /** "this creature", which is always SN */
    Source,
    Player,
    Permanent,
    /** or an ability */
    Spell,
    /** "that player", who can also be the controller of what caused the trigger */
    Payer,
    /** what the sentence is about already, so there is nothing to choose from */
    Same,
    /** not in text, but RN can be this as well */
    PayedCost
}
