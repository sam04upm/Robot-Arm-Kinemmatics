
package com.robotics.kinematics;

public class MatrixUtils {

    // Create a 3x3 homogeneous transformation matrix
    public static double[][] createTransform(
            double angle, double length) {

        double radians = Math.toRadians(angle);

        double cos = Math.cos(radians);
        double sin = Math.sin(radians);

        return new double[][] {
            {cos, -sin, length * cos},
            {sin,  cos, length * sin},
            {0,    0,   1}
        };
    }

    // Multiply two 3x3 matrices
    public static double[][] multiply(
            double[][] A, double[][] B) {

        double[][] result = new double[3][3];

        for (int i = 0; i < 3; i++) {

            for (int j = 0; j < 3; j++) {

                for (int k = 0; k < 3; k++) {

                    result[i][j] += A[i][k] * B[k][j];

                }
            }
        }

        return result;
    }

    // Print a matrix in the terminal
    public static void printMatrix(double[][] matrix) {

        for (int i = 0; i < matrix.length; i++) {

            for (int j = 0; j < matrix[i].length; j++) {

                System.out.printf("%10.4f ", matrix[i][j]);

            }

            System.out.println();
        }
    }
}
