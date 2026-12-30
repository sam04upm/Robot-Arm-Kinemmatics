package com.robotics.ui;

import com.robotics.kinematics.RobotArm2D;

import java.util.Locale;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;

/** Shared, scalable Cartesian view; all geometry comes from the existing FK model. */
public class ArmVisualizer extends Canvas {
    private final GraphicsContext gc;
    private static final Color BACKGROUND = Color.web("#101c2d");
    private static final Color TEXT = Color.web("#ccdded");
    private static final Color CYAN = Color.web("#45d4ed");
    private static final Color AMBER = Color.web("#fbbf24");
    private static final Color GREEN = Color.web("#75efb6");
    private static final Color TARGET = Color.web("#fb7185");

    public ArmVisualizer(double width, double height) {
        super(width, height);
        gc = getGraphicsContext2D();
    }

    public void drawArm(RobotArm2D robot) {
        render(robot, 0, 0, false, true);
    }

    /** IK renders a pose only after the engine has recorded its chromosome. */
    public void drawArm(RobotArm2D robot, double targetX, double targetY, boolean showRecordedPose) {
        render(robot, targetX, targetY, true, showRecordedPose);
    }

    private void render(RobotArm2D robot, double targetX, double targetY, boolean hasTarget, boolean showPose) {
        double width = getWidth(), height = getHeight();
        gc.setFill(BACKGROUND);
        gc.fillRect(0, 0, width, height);
        if (width < 80 || height < 80) { return; }
        gc.setFont(Font.font("Segoe UI", 11));
        gc.setLineCap(StrokeLineCap.BUTT);
        gc.setLineDashes();
        double cx = width / 2, cy = height / 2;
        double pixels = Math.max(1, Math.min(width - 100, height - 78) / 2);
        double outer = robot.getA1() + robot.getA2();
        double extent = hasTarget ? Math.max(outer, Math.max(Math.abs(targetX), Math.abs(targetY))) : outer;
        // Divide before multiplying so extremely small or large valid lengths stay drawable.
        double outerPixels = outer / extent * pixels;
        double innerPixels = Math.abs(robot.getA1() - robot.getA2()) / extent * pixels;
        gc.setFill(Color.web("#142c3c"));
        gc.fillOval(cx - outerPixels, cy - outerPixels, 2 * outerPixels, 2 * outerPixels);
        gc.setFill(BACKGROUND);
        gc.fillOval(cx - innerPixels, cy - innerPixels, 2 * innerPixels, 2 * innerPixels);
        gc.setLineWidth(1);
        gc.setStroke(Color.web("#253c50"));
        for (int tick = -4; tick <= 4; tick++) {
            double offset = tick / 4.0 * pixels;
            gc.strokeLine(cx + offset, cy - pixels, cx + offset, cy + pixels);
            gc.strokeLine(cx - pixels, cy + offset, cx + pixels, cy + offset);
            if (tick != 0) {
                String value = coordinateLabel(tick / 4.0 * extent);
                plotLabel(value, cx + offset - 8, cy + pixels + 18, Color.web("#9db4ca"));
                plotLabel(value, cx - pixels - 36, cy - offset + 4, Color.web("#9db4ca"));
            }
        }
        gc.setStroke(Color.web("#647d96"));
        gc.setLineDashes(5, 5);
        gc.strokeOval(cx - outerPixels, cy - outerPixels, 2 * outerPixels, 2 * outerPixels);
        if (innerPixels > .5) { gc.strokeOval(cx - innerPixels, cy - innerPixels, 2 * innerPixels, 2 * innerPixels); }
        gc.setLineDashes();
        gc.setStroke(Color.web("#839cb6"));
        gc.strokeLine(cx - pixels - 8, cy, cx + pixels + 12, cy);
        gc.strokeLine(cx, cy + pixels + 8, cx, cy - pixels - 12);
        gc.strokeLine(cx + pixels + 12, cy, cx + pixels + 7, cy - 3);
        gc.strokeLine(cx + pixels + 12, cy, cx + pixels + 7, cy + 3);
        gc.strokeLine(cx, cy - pixels - 12, cx - 3, cy - pixels - 7);
        gc.strokeLine(cx, cy - pixels - 12, cx + 3, cy - pixels - 7);
        plotLabel("X", cx + pixels + 21, cy + 4, TEXT);
        plotLabel("Y", cx - 3, cy - pixels - 21, TEXT);
        plotLabel("0", cx - 15, cy + 17, TEXT);
        plotLabel("Cartesian · units", 12, 19, Color.web("#a5b9d0"));
        if (showPose) {
            double[] joint = robot.getJointPosition();
            double[] end = robot.forwardKinematics();
            double bx = cx + joint[0] / extent * pixels, by = cy - joint[1] / extent * pixels;
            double ex = cx + end[0] / extent * pixels, ey = cy - end[1] / extent * pixels;
            gc.setLineCap(StrokeLineCap.ROUND);
            gc.setLineWidth(8);
            gc.setStroke(CYAN); gc.strokeLine(cx, cy, bx, by);
            gc.setStroke(AMBER); gc.strokeLine(bx, by, ex, ey);
            drawJoint(bx, by, CYAN);
            drawJoint(ex, ey, GREEN);
            plotLabel("B · elbow", bx + 12, by - 34, TEXT);
            plotLabel("C · end effector", ex + 12, hasTarget ? ey - 15 : ey + 29, GREEN);
            plotLabel("a1", (cx + bx) / 2 - 19, (cy + by) / 2 - 10, CYAN);
            plotLabel("a2", (bx + ex) / 2 + 10, (by + ey) / 2 + 17, AMBER);
        }
        drawJoint(cx, cy, Color.web("#b4c7dc"));
        plotLabel("A · base", cx - 52, cy + 34, TEXT);
        if (hasTarget) {
            double tx = cx + targetX / extent * pixels, ty = cy - targetY / extent * pixels;
            gc.setLineWidth(2); gc.setStroke(TARGET);
            gc.strokeOval(tx - 8, ty - 8, 16, 16);
            gc.strokeLine(tx - 13, ty, tx + 13, ty); gc.strokeLine(tx, ty - 13, tx, ty + 13);
            plotLabel("Target (" + coordinateLabel(targetX) + ", " + coordinateLabel(targetY) + ")", tx + 14, ty + 27, TARGET);
        }
        if (!showPose) { plotLabel("Awaiting a recorded GA pose", 12, height - 12, TEXT); }
    }

    /** Keep annotations inside the canvas, including at workspace boundary poses. */
    private void plotLabel(String text, double x, double y, Color color) {
        javafx.scene.text.Text measure = new javafx.scene.text.Text(text);
        measure.setFont(gc.getFont());
        double textWidth = measure.getLayoutBounds().getWidth();
        double px = Math.max(7, Math.min(getWidth() - textWidth - 7, x));
        double py = Math.max(14, Math.min(getHeight() - 7, y));
        gc.setFill(color); gc.fillText(text, px, py);
    }

    private void drawJoint(double x, double y, Color color) {
        gc.setFill(BACKGROUND); gc.fillOval(x - 8, y - 8, 16, 16);
        gc.setStroke(color); gc.setLineWidth(2.5); gc.strokeOval(x - 6, y - 6, 12, 12);
        gc.setFill(color); gc.fillOval(x - 2, y - 2, 4, 4);
    }

    private static String coordinateLabel(double value) {
        if (value != 0 && (Math.abs(value) < .001 || Math.abs(value) >= 10000)) {
            return String.format(Locale.ROOT, "%.2g", value);
        }
        return String.format(Locale.ROOT, "%.3f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
