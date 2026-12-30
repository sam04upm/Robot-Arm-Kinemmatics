
package com.robotics.kinematics;

public class TestMatrix {

    public static void main(String[] args) {

        double a1 = 1;
        double a2 = 1;

        double q1 = 30;
        double q2 = 60;

        double[][] T1 =
            MatrixUtils.createTransform(q1, a1);

        double[][] T2 =
            MatrixUtils.createTransform(q2, a2);

        double[][] TFinal =
            MatrixUtils.multiply(T1, T2);

        System.out.println("First Transformation:");
        MatrixUtils.printMatrix(T1);

        System.out.println("\nSecond Transformation:");
        MatrixUtils.printMatrix(T2);

        System.out.println("\nFinal Transformation:");
        MatrixUtils.printMatrix(TFinal);

        System.out.printf("\nEnd-effector X: %.4f%n",
            TFinal[0][2]);

        System.out.printf("End-effector Y: %.4f%n",
            TFinal[1][2]);
    }
}
