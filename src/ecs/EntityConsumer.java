package ecs;

@FunctionalInterface
public interface EntityConsumer<T extends Component> {
    void accept(Entity mEntity, T mComponent);
}
