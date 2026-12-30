package com.robotics.app;

import com.robotics.kinematics.RobotArm2D;
import com.robotics.ui.ArmVisualizer;
import com.robotics.ui.InverseKinematicsPane;

import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.scene.control.Tooltip;
import javafx.scene.control.Separator;
import javafx.stage.Stage;
import javafx.stage.Screen;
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
    private Label poseMetric;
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
    private InverseKinematicsPane inverseKinematicsPane;

    @Override
    public void start(Stage stage) {
        robot = new RobotArm2D(1, 1);
        robot.setAngles(30, 60);
        visualizer = new ArmVisualizer(700, 500);
        a1Field = studioInput("1.0", "Link 1 length in workspace units. Must be positive.");
        a2Field = studioInput("1.0", "Link 2 length in workspace units. Must be positive.");
        q1Field = studioInput("30", "Shoulder angle in degrees, counterclockwise from +X.");
        q2Field = studioInput("60", "Elbow angle in degrees, relative to link 1.");
        a1Field.setId("fk-a1"); a2Field.setId("fk-a2");
        q1Field.setId("fk-q1"); q2Field.setId("fk-q2");
        jointResult = studioLabel("", "coordinate-value");
        endResult = studioLabel("", "coordinate-value");
        poseMetric = studioLabel("", "metric-value");
        statusLabel = studioLabel("Ready. Set joint angles to calculate a pose.", "status-detail");
        statusLabel.setWrapText(true);
        statusLabel.setId("fk-status");

        Button calculate = studioButton("Calculate & Draw", "primary-button", "Calculate FK and animate to the requested joint angles.");
        Button reverse = studioButton("Reverse Motion", "secondary-button", "Animate back to the previous pose once, restoring its link lengths.");
        Button reset = studioButton("Reset", "quiet-button", "Stop motion and restore lengths 1, 1 and angles 0°, 0°.");
        calculate.setOnAction(event -> calculateAndDraw());
        reverse.setOnAction(event -> reverseMotion());
        reset.setOnAction(event -> resetRobot());
        for (TextField field : new TextField[] {a1Field, a2Field, q1Field, q2Field}) {
            field.setOnAction(event -> calculateAndDraw());
        }
        VBox config = studioCard("Robot configuration");
        config.getChildren().addAll(studioField("Link 1 · a1 (units)", a1Field),
                studioField("Link 2 · a2 (units)", a2Field), new Separator(),
                studioField("Shoulder · q1 (°)", q1Field), studioField("Elbow · q2 (°)", q2Field));
        Label convention = studioLabel("Positive angles rotate counterclockwise. q2 is relative to link 1.", "field-hint");
        convention.setWrapText(true);
        config.getChildren().add(convention);
        VBox actions = new VBox(8, calculate, reverse, reset, statusLabel);
        actions.setPadding(new Insets(12, 0, 0, 0));
        BorderPane sidebar = new BorderPane(studioScroll(config));
        sidebar.setBottom(actions);
        sidebar.setPrefWidth(270);
        sidebar.setMinWidth(250);
        sidebar.setMaxWidth(270);
        sidebar.setId("fk-sidebar");

        VBox workspace = studioCard("Cartesian workspace");
        workspace.setId("fk-workspace-card");
        StackPane canvas = new StackPane(visualizer);
        canvas.setMinSize(0, 240);
        canvas.setPrefSize(600, 400);
        visualizer.widthProperty().bind(canvas.widthProperty());
        visualizer.heightProperty().bind(canvas.heightProperty());
        visualizer.widthProperty().addListener(observable -> visualizer.drawArm(robot));
        visualizer.heightProperty().addListener(observable -> visualizer.drawArm(robot));
        VBox.setVgrow(canvas, Priority.ALWAYS);
        Label legend = studioLabel("A  Base     B  Elbow     C  End effector     ·     Dashed circles: workspace bounds", "subtle-label");
        legend.setWrapText(true);
        workspace.getChildren().addAll(canvas, legend);
        VBox jointCard = studioCard("Joint B · position (units)");
        VBox endCard = studioCard("End effector C · position (units)");
        jointResult.setWrapText(true); endResult.setWrapText(true);
        jointCard.getChildren().add(jointResult); endCard.getChildren().add(endResult);
        jointCard.setMinWidth(0); endCard.setMinWidth(0);
        HBox coordinates = new HBox(12, jointCard, endCard);
        HBox.setHgrow(jointCard, Priority.ALWAYS); HBox.setHgrow(endCard, Priority.ALWAYS);
        jointCard.setPrefWidth(400); endCard.setPrefWidth(400);
        VBox pose = studioCard("Current joint angles");
        pose.getChildren().add(poseMetric);
        VBox content = new VBox(12, workspace, coordinates, pose);
        content.setMinWidth(0);
        VBox.setVgrow(workspace, Priority.ALWAYS);
        ScrollPane fkWorkspaceScroll = studioScroll(content);
        fkWorkspaceScroll.setId("fk-workspace-scroll");
        fkWorkspaceScroll.setFitToHeight(true);
        fkWorkspaceScroll.setMinSize(0, 0);
        BorderPane fk = new BorderPane(fkWorkspaceScroll);
        fk.setId("forward-kinematics-pane");
        fk.getStyleClass().add("studio-page");
        fk.setPadding(new Insets(14));
        fk.setLeft(sidebar);
        BorderPane.setMargin(sidebar, new Insets(0, 14, 0, 0));
        fk.setMinHeight(0);
        updateResults();

        inverseKinematicsPane = new InverseKinematicsPane();
        TabPane tabs = new TabPane(new Tab("Forward Kinematics", fk), new Tab("Inverse Kinematics", inverseKinematicsPane));
        tabs.setId("kinematics-tabs");
        tabs.getStyleClass().add("application-tabs");
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Label brand = studioLabel("SCARA Kinematics Studio", "brand-title");
        Label subtitle = studioLabel("CSC4702  /  Robotic System Development", "brand-subtitle");
        Label mark = studioLabel("SC", "brand-mark");
        Region gap = new Region(); HBox.setHgrow(gap, Priority.ALWAYS);
        Label mode = studioLabel("2R PLANAR ARM", "header-tag");
        HBox header = new HBox(14, mark, new VBox(3, brand, subtitle), gap, mode);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("application-header");
        Label status = studioLabel("", "status-bar-message");
        status.setId("studio-status-message");
        status.setMinWidth(0); status.setMaxWidth(Double.MAX_VALUE);
        Tooltip statusTooltip = new Tooltip(); statusTooltip.textProperty().bind(status.textProperty());
        status.setTooltip(statusTooltip);
        HBox.setHgrow(status, Priority.ALWAYS);
        status.textProperty().bind(statusLabel.textProperty());
        Label section = studioLabel("FORWARD KINEMATICS", "status-bar-section");
        tabs.getSelectionModel().selectedIndexProperty().addListener((observable, oldValue, selected) -> {
            status.textProperty().unbind();
            if (selected.intValue() == 1) {
                status.textProperty().bind(inverseKinematicsPane.statusMessageProperty());
                section.setText("INVERSE KINEMATICS");
            } else {
                status.textProperty().bind(statusLabel.textProperty());
                section.setText("FORWARD KINEMATICS");
            }
        });
        HBox statusBar = new HBox(18, section, status, studioLabel("Degrees · workspace units", "subtle-label"));
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.getStyleClass().add("application-status-bar");
        BorderPane shell = new BorderPane(tabs);
        shell.setTop(header); shell.setBottom(statusBar);
        shell.getStyleClass().add("studio-root");
        javafx.geometry.Rectangle2D screen = Screen.getPrimary().getVisualBounds();
        Scene scene = new Scene(shell, Math.min(1440, screen.getWidth() - 50), Math.min(900, screen.getHeight() - 60));
        scene.getStylesheets().add(MainApp.class.getResource("/com/robotics/robotics.css").toExternalForm());
        stage.setTitle("SCARA Kinematics Studio");
        stage.setScene(scene);
        stage.setMinWidth(1000); stage.setMinHeight(640);
        stage.show();
    }

    private static Label studioLabel(String text, String style) {
        Label label = new Label(text); label.getStyleClass().add(style); return label;
    }

    private static TextField studioInput(String value, String tip) {
        TextField field = new TextField(value); field.setTooltip(new Tooltip(tip)); return field;
    }

    private static Button studioButton(String text, String style, String tip) {
        Button button = new Button(text); button.getStyleClass().add(style);
        button.setTooltip(new Tooltip(tip)); button.setMaxWidth(Double.MAX_VALUE); return button;
    }

    private static VBox studioCard(String title) {
        VBox card = new VBox(10, studioLabel(title, "card-title"));
        card.getStyleClass().add("ik-card"); card.setPadding(new Insets(12)); return card;
    }

    private static VBox studioField(String title, TextField input) {
        Label label = studioLabel(title, "field-label"); label.setLabelFor(input);
        return new VBox(5, label, input);
    }

    private static ScrollPane studioScroll(javafx.scene.Node content) {
        ScrollPane scroll = new ScrollPane(content); scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("form-scroll"); return scroll;
    }

    private void motionStatus(String type) {
        statusLabel.getStyleClass().setAll("status-detail", "text-" + type);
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

            motionStatus("running");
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

            motionStatus("success");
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

        motionStatus("running");
        statusLabel.setText("Reversing motion...");
    }

    // Update coordinate labels
    private void updateResults() {

        double[] joint = robot.getJointPosition();

        double[] end = robot.forwardKinematics();
        poseMetric.setText(String.format(java.util.Locale.ROOT, "q1  %.3f°     ·     q2  %.3f°", robot.getQ1(), robot.getQ2()));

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

        motionStatus("success");
        statusLabel.setText("Robot has been reset.");
    }

    // Display input errors
    private void showError(String message) {

        motionStatus("error");

        statusLabel.setText(message);
    }

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void stop() {
        if (timeline != null) {
            timeline.stop();
        }
        if (inverseKinematicsPane != null) {
            inverseKinematicsPane.close();
        }
    }
}
