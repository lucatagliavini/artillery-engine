package ecs;

public interface GameSystem {
    Stage getStage();
    void update(World mWorld, double fDeltaTime);
}
