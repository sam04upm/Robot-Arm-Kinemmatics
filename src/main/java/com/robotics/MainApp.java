
package com.robotics;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.util.Duration;

public class MainApp extends Application {

    private RobotArm2D robot;
    private ArmVisualizer visualizer;
    private TextField a1Field;
    private TextField a2Field;
    private TextField q1Field;
    private TextField q2Field;

    private Label jointResult;
    private Label endResult;
    private Label statusLabel;
    // Store previous robot configuration
    private double previousA1;
    private double previousA2;
    private double previousQ1;
    private double previousQ2;

    // Track motion state
    private boolean hasPreviousPose = false;
    private boolean isAnimating = false;

    // Animation controller
    private Timeline timeline;

    @Override
    public void start(Stage stage) {

        // Create the robot
        robot = new RobotArm2D(1, 1);
        robot.setAngles(30, 60);

        // Create robot visualization
        visualizer = new ArmVisualizer(700, 500);
        visualizer.drawArm(robot);

        // Application header
        Label title = new Label("SCARA Robot Simulator");
        title.setStyle(
                "-fx-font-size: 26px;" +
                        "-fx-font-weight: bold;");

        Label subtitle = new Label(
                "Part A - Forward Kinematics");

        VBox header = new VBox(5, title, subtitle);
        header.setAlignment(Pos.CENTER);
        header.setPadding(new Insets(15));

        // User input fields
        a1Field = new TextField("1.0");
        a2Field = new TextField("1.0");
        q1Field = new TextField("30");
        q2Field = new TextField("60");

        // Buttons
        Button calculateButton = new Button("Calculate & Draw");

        Button reverseButton = new Button("Reverse Motion");

        Button resetButton = new Button("Reset");

        calculateButton.setMaxWidth(Double.MAX_VALUE);
        resetButton.setMaxWidth(Double.MAX_VALUE);
        reverseButton.setMaxWidth(Double.MAX_VALUE);

        calculateButton.setStyle(
                "-fx-background-color: #2563eb;" +
                        "-fx-text-fill: white;" +
                        "-fx-font-weight: bold;" +
                        "-fx-padding: 10;");

        // Button actions
        calculateButton.setOnAction(
                event -> calculateAndDraw());

        resetButton.setOnAction(
                event -> resetRobot());

        reverseButton.setOnAction(
                event -> reverseMotion());

        // Input panel
        Label configTitle = new Label("Robot Configuration");

        configTitle.setStyle(
                "-fx-font-size: 18px;" +
                        "-fx-font-weight: bold;");

        VBox inputPanel = new VBox(10);
        inputPanel.setPadding(new Insets(20));
        inputPanel.setPrefWidth(230);

        inputPanel.setStyle(
                "-fx-background-color: white;" +
                        "-fx-background-radius: 8;");

        inputPanel.getChildren().addAll(
                configTitle,
                new Label("Arm Length (a1)"),
                a1Field,
                new Label("Arm Length (a2)"),
                a2Field,
                new Label("Joint Angle q1 (degrees)"),
                q1Field,
                new Label("Joint Angle q2 (degrees)"),
                q2Field,
                calculateButton,
                reverseButton,
                resetButton);

        // Output labels
        jointResult = new Label();
        endResult = new Label();
        statusLabel = new Label();

        jointResult.setStyle("-fx-font-size: 15px;");

        endResult.setStyle(
                "-fx-font-size: 18px;" +
                        "-fx-font-weight: bold;" +
                        "-fx-text-fill: #15803d;");

        statusLabel.setWrapText(true);

        // Result panel
        VBox resultPanel = new VBox(
                8,
                jointResult,
                endResult,
                statusLabel);

        resultPanel.setAlignment(Pos.CENTER);
        resultPanel.setPadding(new Insets(15));

        // Visualization panel
        VBox visualizationPanel = new VBox(
                10,
                visualizer,
                resultPanel);

        visualizationPanel.setAlignment(Pos.CENTER);

        // Main application layout
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(15));

        root.setStyle(
                "-fx-background-color: #f1f5f9;");

        root.setTop(header);
        root.setLeft(inputPanel);
        root.setCenter(visualizationPanel);

        BorderPane.setMargin(
                inputPanel,
                new Insets(0, 15, 0, 0));

        // Display initial coordinates
        updateResults();

        // Application window
        Scene scene = new Scene(root, 1050, 720);

        stage.setTitle(
                "CSC4702 - Robotics Assignment");

        stage.setScene(scene);
        stage.setMinWidth(990);
        stage.setMinHeight(700);
        stage.show();
    }

    // Read inputs and update the robot
    private void calculateAndDraw() {

        try {

            double a1 = Double.parseDouble(
                    a1Field.getText());

            double a2 = Double.parseDouble(
                    a2Field.getText());

            double q1 = Double.parseDouble(
                    q1Field.getText());

            double q2 = Double.parseDouble(
                    q2Field.getText());

            // Validate numerical values
            if (!Double.isFinite(a1)
                    || !Double.isFinite(a2)
                    || !Double.isFinite(q1)
                    || !Double.isFinite(q2)
                    || !Double.isFinite(a1 + a2)) {

                showError(
                        "Please enter valid finite numbers.");

                return;
            }

            // Validate arm lengths
            if (a1 <= 0 || a2 <= 0) {

                showError(
                        "Arm lengths must be greater than zero.");

                return;
            }

            // Prevent overlapping animations
            if (isAnimating) {
                return;
            }

            // Save the previous robot configuration
            previousA1 = robot.getA1();
            previousA2 = robot.getA2();
            previousQ1 = robot.getQ1();
            previousQ2 = robot.getQ2();

            hasPreviousPose = true;

            // Update arm lengths
            robot.setLengths(a1, a2);

            // Animate to the requested angles
            animateMotion(q1, q2);

            statusLabel.setStyle("-fx-text-fill: blue;");
            statusLabel.setText("Animating robot movement...");

        } catch (NumberFormatException e) {

            showError(
                    "Please enter valid numerical values.");
        }
    }

    // Animate the robotic arm
    private void animateMotion(double targetQ1, double targetQ2) {

        if (isAnimating) {
            return;
        }

        isAnimating = true;

        double startQ1 = robot.getQ1();
        double startQ2 = robot.getQ2();

        int totalFrames = 60;

        timeline = new Timeline();

        for (int i = 1; i <= totalFrames; i++) {

            final double progress = (double) i / totalFrames;

            KeyFrame frame = new KeyFrame(
                    Duration.millis(i * 20),
                    event -> {

                        double currentQ1 = (1 - progress) * startQ1
                                + progress * targetQ1;

                        double currentQ2 = (1 - progress) * startQ2
                                + progress * targetQ2;

                        robot.setAngles(currentQ1, currentQ2);

                        visualizer.drawArm(robot);

                        updateResults();
                    });

            timeline.getKeyFrames().add(frame);
        }

        timeline.setOnFinished(event -> {

            robot.setAngles(targetQ1, targetQ2);

            visualizer.drawArm(robot);

            updateResults();

            q1Field.setText(String.valueOf(targetQ1));
            q2Field.setText(String.valueOf(targetQ2));

            isAnimating = false;

            statusLabel.setStyle("-fx-text-fill: green;");
            statusLabel.setText("Motion completed successfully.");
        });

        timeline.play();
    }

    // Reverse the previous robot movement
    private void reverseMotion() {
        if (isAnimating) {
            return;
        }

        if (!hasPreviousPose) {
            showError("No previous motion to reverse.");
            return;
        }

        // Restore previous arm lengths
        robot.setLengths(previousA1, previousA2);

        // Update input fields
        a1Field.setText(String.valueOf(previousA1));
        a2Field.setText(String.valueOf(previousA2));

        // Animate back to the previous angles
        animateMotion(previousQ1, previousQ2);

        hasPreviousPose = false;

        statusLabel.setStyle("-fx-text-fill: blue;");
        statusLabel.setText("Reversing motion...");
    }

    // Update coordinate labels
    private void updateResults() {

        double[] joint = robot.getJointPosition();

        double[] end = robot.forwardKinematics();

        jointResult.setText(
                String.format(
                        "Joint B: X = %.4f, Y = %.4f",
                        joint[0], joint[1]));

        endResult.setText(
                String.format(
                        "End-effector C: X = %.4f, Y = %.4f",
                        end[0], end[1]));
    }

    // Reset robot configuration

    // Reset robot configuration
    private void resetRobot() {

        // Stop any running animation
        if (timeline != null) {
            timeline.stop();
        }

        isAnimating = false;
        hasPreviousPose = false;

        // Reset input fields
        a1Field.setText("1.0");
        a2Field.setText("1.0");
        q1Field.setText("0");
        q2Field.setText("0");

        // Reset robot configuration
        robot.setLengths(1.0, 1.0);
        robot.setAngles(0, 0);

        // Redraw robot and update coordinates
        visualizer.drawArm(robot);
        updateResults();

        statusLabel.setStyle("-fx-text-fill: green;");
        statusLabel.setText("Robot has been reset.");
    }

    // Display input errors
    private void showError(String message) {

        statusLabel.setStyle(
                "-fx-text-fill: red;");

        statusLabel.setText(message);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
