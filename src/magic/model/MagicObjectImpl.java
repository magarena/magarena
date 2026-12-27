package magic.model;

public abstract class MagicObjectImpl implements MagicObject {
    @Override
    public boolean isFriend(final MagicObject other) {
        return getController() == other.getController();
    }

    @Override
    public boolean isEnemy(final MagicObject other) {
        return getOpponent() == other.getController();
    }

    @Override
    public MagicPlayer getOpponent() {
        return getController().getOpponent();
    }

    @Override
    public boolean isCreaturePermanent() {
        return isPermanent() && hasType(MagicType.Creature);
    }

    @Override
    public boolean isPlaneswalkerPermanent() {
        return isPermanent() && hasType(MagicType.Planeswalker);
    }

    @Override
    public boolean isInstantOrSorcerySpell() {
        return isSpell(MagicType.Instant) || isSpell(MagicType.Sorcery);
    }

    @Override
    public boolean isSpell(MagicType type) {
        return isSpell() && hasType(type);
    }

    @Override
    public boolean isSpell(MagicSubType subType) {
        return isSpell() && hasSubType(subType);
    }

    @Override
    public boolean isToken() {
        return this instanceof MagicPermanent permanent && permanent.isToken();
    }

    @Override
    public boolean hasCounters(final MagicCounterType counterType) {
        return getCounters(counterType) > 0;
    }

    @Override
    public boolean shareColor(final MagicObject other) {
        return (getColorFlags() & other.getColorFlags()) != 0;
    }

    public static long getStateId(final Object obj) {
        if (obj == null) {
            return -1L;
        } else if (obj instanceof MagicPlayer player) {
            return player.getId();
        } else if (obj instanceof MagicObject object) {
            return object.getStateId();
        } else if (obj instanceof MagicPayedCost cost) {
            return cost.getStateId();
        } else if (obj instanceof MagicCardList cards) {
            return cards.getStateId();
        } else if (obj instanceof MagicPermanentList permanents) {
            return permanents.getStateId();
        } else if (obj instanceof MagicMappable<?> mappable) {
            return mappable.getId();
        } else {
            return obj.hashCode();
        }
    }
}
