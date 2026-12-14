package ecs.components;

import ecs.Component;
import math.physics.body.RigidBody;

public class PhysicsBodyComponent implements Component {

    public final RigidBody mBody;

    public PhysicsBodyComponent(RigidBody mBody) {
        this.mBody = mBody;
    }
}
