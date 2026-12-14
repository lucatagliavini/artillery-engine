package ecs;

@FunctionalInterface
public interface EntityBiConsumer<A extends Component, B extends Component> {
    void accept(Entity mEntity, A mA, B mB);
}
