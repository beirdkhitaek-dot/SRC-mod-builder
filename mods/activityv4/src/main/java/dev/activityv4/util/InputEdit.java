package dev.activityv4.util;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;

@Environment(value=EnvType.CLIENT)
public final class InputEdit {
    private final PlayerInput original;
    public boolean forward;
    public boolean backward;
    public boolean left;
    public boolean right;
    public boolean jump;
    public boolean sneak;
    public boolean sprint;

    public InputEdit(PlayerInput input) {
        this.original = input;
        this.forward = input.forward();
        this.backward = input.backward();
        this.left = input.left();
        this.right = input.right();
        this.jump = input.jump();
        this.sneak = input.sneak();
        this.sprint = input.sprint();
    }

    public boolean isMoving() {
        return this.forward != this.backward || this.left != this.right;
    }

    public PlayerInput build() {
        return new PlayerInput(this.forward, this.backward, this.left, this.right, this.jump, this.sneak, this.sprint);
    }

    public boolean isChanged() {
        return !this.build().equals(this.original);
    }

    public Vec2f moveVector() {
        float strafe = (this.left ? 1 : 0) - (this.right ? 1 : 0);
        float ahead = (this.forward ? 1 : 0) - (this.backward ? 1 : 0);
        return new Vec2f(strafe, ahead);
    }
}
