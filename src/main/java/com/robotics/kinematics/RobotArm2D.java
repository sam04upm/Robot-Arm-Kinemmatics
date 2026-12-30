
package com.robotics.kinematics;

public class RobotArm2D {

    // Robot arm attributes
    private double a1;
    private double a2;
    private double q1;
    private double q2;

    // Constructor
    public RobotArm2D(double a1, double a2) {
        this.a1 = a1;
        this.a2 = a2;
        this.q1 = 0;
        this.q2 = 0;
    }

    // Update arm lengths
    public void setLengths(double a1, double a2) {
        this.a1 = a1;
        this.a2 = a2;
    }

    // Update joint angles
    public void setAngles(double q1, double q2) {
        this.q1 = q1;
        this.q2 = q2;
    }

    // First transformation matrix
    public double[][] getT1() {
        return MatrixUtils.createTransform(q1, a1);
    }

    // Second transformation matrix
    public double[][] getT2() {
        return MatrixUtils.createTransform(q2, a2);
    }

    // Final transformation matrix
    public double[][] getFinalTransform() {
        return MatrixUtils.multiply(getT1(), getT2());
    }

    // Calculate second joint position
    public double[] getJointPosition() {

        double[][] T1 = getT1();

        return new double[] {
            T1[0][2],
            T1[1][2]
        };
    }

    // Calculate end-effector position
    public double[] forwardKinematics() {

        double[][] T = getFinalTransform();

        return new double[] {
            T[0][2],
            T[1][2]
        };
    }

    // Getters
    public double getA1() {
        return a1;
    }

    public double getA2() {
        return a2;
    }

    public double getQ1() {
        return q1;
    }

    public double getQ2() {
        return q2;
    }
}
