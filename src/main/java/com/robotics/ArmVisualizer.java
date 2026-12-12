
package com.robotics;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;

public class ArmVisualizer extends Canvas {

    private final GraphicsContext gc;

    // Constructor
    public ArmVisualizer(double width, double height) {

        super(width, height);

        gc = getGraphicsContext2D();
    }

    // Draw the robotic arm
    public void drawArm(RobotArm2D robot) {

        double width = getWidth();
        double height = getHeight();

        // Centre of the canvas
        double centerX = width / 2;
        double centerY = height / 2;

        // Automatically scale according to arm lengths
        double scale = Math.min(width, height) * 0.42
                / (robot.getA1() + robot.getA2());

        // Clear the canvas
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, width, height);

        // Draw grid
        drawGrid(centerX, centerY, scale);

        // Draw X and Y axes
        gc.setStroke(Color.GRAY);
        gc.setLineWidth(1.5);

        gc.strokeLine(
            0, centerY, width, centerY
        );

        gc.strokeLine(
            centerX, 0, centerX, height
        );

        // Label axes
        gc.setFill(Color.BLACK);
        gc.fillText("X", width - 20, centerY - 10);
        gc.fillText("Y", centerX + 10, 20);

        // Maximum reachable workspace
        double reach =
            (robot.getA1() + robot.getA2()) * scale;

        gc.setStroke(Color.LIGHTGRAY);
        gc.setLineWidth(1);
        gc.setLineDashes(5, 5);

        gc.strokeOval(
            centerX - reach,
            centerY - reach,
            reach * 2,
            reach * 2
        );

        gc.setLineDashes();

        // Get mathematical coordinates
        double[] joint = robot.getJointPosition();

        double[] endEffector =
            robot.forwardKinematics();

        // Convert to screen coordinates
        double jointX =
            centerX + joint[0] * scale;

        double jointY =
            centerY - joint[1] * scale;

        double endX =
            centerX + endEffector[0] * scale;

        double endY =
            centerY - endEffector[1] * scale;

        // Draw first arm
        gc.setStroke(Color.DODGERBLUE);
        gc.setLineWidth(12);

        gc.strokeLine(
            centerX, centerY,
            jointX, jointY
        );

        // Draw second arm
        gc.setStroke(Color.ORANGE);
        gc.setLineWidth(12);

        gc.strokeLine(
            jointX, jointY,
            endX, endY
        );

        // Draw robot joints
        drawJoint(centerX, centerY, Color.DARKSLATEGRAY);
        drawJoint(jointX, jointY, Color.DARKSLATEGRAY);
        drawJoint(endX, endY, Color.FORESTGREEN);

        // Label the joints
        gc.setFill(Color.BLACK);

        gc.fillText("A", centerX - 18, centerY + 20);
        gc.fillText("B", jointX + 12, jointY + 15);

        // Label the end-effector
        gc.setFill(Color.FORESTGREEN);

        gc.fillText(
            String.format(
                "C (%.3f, %.3f)",
                endEffector[0],
                endEffector[1]
            ),
            endX + 12,
            endY - 12
        );

        // Display robot information
        gc.setFill(Color.BLACK);

        gc.fillText(
            String.format(
                "q1 = %.1f° | q2 = %.1f°",
                robot.getQ1(),
                robot.getQ2()
            ),
            15,
            height - 35
        );

        gc.fillText(
            String.format(
                "a1 = %.2f | a2 = %.2f",
                robot.getA1(),
                robot.getA2()
            ),
            15,
            height - 15
        );
    }

    // Draw a circular joint
    private void drawJoint(
            double x, double y, Color color) {

        double radius = 8;

        gc.setFill(color);

        gc.fillOval(
            x - radius,
            y - radius,
            radius * 2,
            radius * 2
        );
    }

    // Draw background grid
    private void drawGrid(
            double centerX,
            double centerY,
            double scale) {

        gc.setStroke(Color.rgb(230, 230, 230));
        gc.setLineWidth(0.8);

        double spacing = Math.max(25, scale / 2);

        for (double x = centerX;
                x < getWidth(); x += spacing) {

            gc.strokeLine(x, 0, x, getHeight());
        }

        for (double x = centerX - spacing;
                x >= 0; x -= spacing) {

            gc.strokeLine(x, 0, x, getHeight());
        }

        for (double y = centerY;
                y < getHeight(); y += spacing) {

            gc.strokeLine(0, y, getWidth(), y);
        }

        for (double y = centerY - spacing;
                y >= 0; y -= spacing) {

            gc.strokeLine(0, y, getWidth(), y);
        }
    }
}
