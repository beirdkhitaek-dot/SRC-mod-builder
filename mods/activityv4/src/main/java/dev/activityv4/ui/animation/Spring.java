package dev.activityv4.ui.animation;

public final class Spring {
    private final AnimationCategory category;
    private double responseSeconds;
    private double position;
    private double velocity;
    private double restTarget;
    private double lastUpdateSeconds = -1.0;

    public Spring(double initialResponse, AnimationCategory springCategory, double initialPosition) {
        this.responseSeconds = initialResponse;
        this.category = springCategory;
        this.position = this.restTarget = initialPosition;
    }

    public Spring withResponse(double newResponse) {
        this.responseSeconds = newResponse;
        return this;
    }

    public double follow(double newTarget) {
        this.restTarget = newTarget;
        return this.step();
    }

    public double step() {
        double response;
        double now = AnimationClock.nowSeconds();
        if (this.lastUpdateSeconds < 0.0) {
            this.lastUpdateSeconds = now;
        }
        double deltaSeconds = now - this.lastUpdateSeconds;
        this.lastUpdateSeconds = now;
        if (deltaSeconds <= 0.0) {
            return this.position;
        }
        response = AnimationClock.isCategoryEnabled(this.category) ? this.responseSeconds / AnimationClock.speed() : 0.0;
        if (AnimationClock.isReducedMotion()) {
            response = Math.min(response, 0.09);
        }
        if (response <= 1.0E-4) {
            this.position = this.restTarget;
            this.velocity = 0.0;
            return this.position;
        }
        double angularFrequency = 4.744 / response;
        double displacement = this.position - this.restTarget;
        double decay = Math.exp(-angularFrequency * deltaSeconds);
        double momentum = this.velocity + angularFrequency * displacement;
        this.position = this.restTarget + (displacement + momentum * deltaSeconds) * decay;
        this.velocity = (this.velocity - angularFrequency * momentum * deltaSeconds) * decay;
        if (Math.abs(this.position - this.restTarget) < 1.0E-4 && Math.abs(this.velocity) < 0.001) {
            this.position = this.restTarget;
            this.velocity = 0.0;
        }
        return this.position;
    }

    public float stepFloat() {
        return (float)this.step();
    }

    public Spring jumpTo(double newPosition) {
        this.position = this.restTarget = newPosition;
        this.velocity = 0.0;
        return this;
    }

    public Spring addImpulse(double impulse) {
        this.velocity += impulse;
        return this;
    }

    public double targetPosition() {
        return this.restTarget;
    }

    public boolean isAtRest() {
        return this.position == this.restTarget && this.velocity == 0.0;
    }
}
