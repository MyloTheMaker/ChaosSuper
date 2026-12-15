package dev.chaossuper.robot;

/** Anything drawn with the Comet robot model: its design and what pose it's in. */
public interface RobotBody {
    int WALK = 0, HOVER = 1, DASH_CHARGE = 2, DASH = 3, BLAST = 4, SHIELD = 5, AIM = 6, STANDBY = 7;

    RobotDesign robotDesign();

    int robotPose();
}
