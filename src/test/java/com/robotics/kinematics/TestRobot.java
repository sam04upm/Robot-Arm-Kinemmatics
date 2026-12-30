
package com.robotics.kinematics;

public class TestRobot {

    public static void main(String[] args) {

        // Create the robot
        RobotArm2D robot = new RobotArm2D(1, 1);

        // Set rotation angles
        robot.setAngles(30, 60);

        // Calculate positions
        double[] joint = robot.getJointPosition();

        double[] endEffector =
            robot.forwardKinematics();

        // Display robot configuration
        System.out.println("===== SCARA ROBOT =====");

        System.out.println("Arm 1: " + robot.getA1());
        System.out.println("Arm 2: " + robot.getA2());
        System.out.println("Angle 1: " + robot.getQ1());
        System.out.println("Angle 2: " + robot.getQ2());

        // Display second joint position
        System.out.println("\nSecond Joint (B):");

        System.out.printf("X = %.4f%n", joint[0]);
        System.out.printf("Y = %.4f%n", joint[1]);

        // Display end-effector position
        System.out.println("\nEnd-Effector (C):");

        System.out.printf("X = %.4f%n", endEffector[0]);
        System.out.printf("Y = %.4f%n", endEffector[1]);

        // Display final transformation matrix
        System.out.println("\nFinal Transformation:");

        MatrixUtils.printMatrix(
            robot.getFinalTransform()
        );
    }
}
