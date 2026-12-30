package com.robotics.ui;

import com.robotics.ga.GAConfig;
import com.robotics.ga.GAResult;
import com.robotics.ga.GenerationResult;
import com.robotics.kinematics.RobotArm2D;
import com.robotics.service.IKRunRequest;
import com.robotics.service.IKSolverTask;
import com.robotics.util.IKCsvExporter;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import javafx.animation.Animation;
import javafx.animation.AnimationTimer;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.SortedList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.util.Duration;

/** Independent IK workspace. All display state is owned by the JavaFX thread. */
public final class InverseKinematicsPane extends BorderPane implements AutoCloseable {

    private final TextField a1Field = input("ik-a1", "1.0");
    private final TextField a2Field = input("ik-a2", "1.0");
    private final TextField xField = input("ik-target-x", "1.0");
    private final TextField yField = input("ik-target-y", "1.0");
    private final TextField populationField = input("ik-population", "200");
    private final TextField generationsField = input("ik-generations", "2000");
    private final TextField crossoverField = input("ik-crossover", "0.8");
    private final TextField mutationField = input("ik-mutation", "0.2");
    private final TextField seedField = input("ik-seed", "42");
    private final List<TextField> inputs = List.of(a1Field, a2Field, xField, yField,
            populationField, generationsField, crossoverField, mutationField, seedField);
    private final Button runButton = button("Run GA", "ik-run", "primary-button");
    private final Button cancelButton = button("Cancel", "ik-cancel", "secondary-button");
    private final Button resetButton = button("Reset", "ik-reset", "quiet-button");
    private final Button replayButton = button("Replay", "ik-replay", "secondary-button");
    private final Button pauseButton = button("Pause", "ik-pause", "quiet-button");
    private final Button exportButton = button("Export CSV", "ik-export", "secondary-button");
    private final Label statusBadge = label("Ready", "status-badge");
    private final Label statusDetail = label("Set a target, then run the genetic search.", "status-detail");
    private final Label poseLabel = label("No recorded pose", "subtle-label");
    private final Label rowCount = label("0 generations", "subtle-label");
    private final Label q1Result = metric("—", "ik-result-q1");
    private final Label q2Result = metric("—", "ik-result-q2");
    private final Label xResult = metric("—", "ik-result-x");
    private final Label yResult = metric("—", "ik-result-y");
    private final Label errorResult = metric("—", "ik-result-error");
    private final Label generationResult = metric("—", "ik-result-generation");
    private final Label timeResult = metric("—", "ik-result-time");
    private final Label seedResult = metric("—", "ik-result-seed");
    private final Label resultStatus = metric("No run yet", "ik-result-status");
    private final ProgressBar progress = new ProgressBar(0);
    private final Slider scrubber = new Slider(0, 1, 0);
    private final Slider speed = new Slider(0.25, 4, 1);
    private final ArmVisualizer visualizer = new ArmVisualizer(520, 310);
    private final RobotArm2D displayRobot = new RobotArm2D(1, 1);
    private final ObservableList<GenerationResult> history = FXCollections.observableArrayList();
    private final TableView<GenerationResult> table = new TableView<>();
    private final NumberAxis generationAxis = new NumberAxis(0, 1, 1);
    private final NumberAxis errorAxis = new NumberAxis();
    private final LineChart<Number, Number> chart = new LineChart<>(generationAxis, errorAxis);
    private final XYChart.Series<Number, Number> errorSeries = new XYChart.Series<>();
    private final XYChart.Series<Number, Number> thresholdSeries = new XYChart.Series<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(action -> {
        Thread worker = new Thread(action, "ik-worker");
        worker.setDaemon(true);
        return worker;
    });
    private final Timeline playback;
    private final AnimationTimer livePump;
    private IKSolverTask activeTask;
    private Task<Path> exportTask;
    private IKRunRequest currentRequest;
    private IKRunRequest previewRequest = new IKRunRequest(1, 1, 1, 1, GAConfig.defaults());
    private GAResult lastResult;
    private GenerationResult displayed;
    private long elapsedNanos;
    private long version;
    private boolean busy;
    private boolean closed;
    private boolean syncing;
    private boolean updatingForm;

    public InverseKinematicsPane() {
        setId("inverse-kinematics-pane");
        getStyleClass().add("ik-root");
        setPadding(new Insets(14));
        setMinHeight(0);
        statusBadge.setId("ik-status");
        statusDetail.setId("ik-status-detail");
        statusDetail.setWrapText(true);
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setPrefHeight(5);
        progress.getStyleClass().add("search-progress");

        setLeft(buildControls());
        ScrollPane workspaceScroll = new ScrollPane(buildWorkspace());
        workspaceScroll.setId("ik-workspace-scroll");
        workspaceScroll.getStyleClass().add("form-scroll");
        workspaceScroll.setFitToWidth(true);
        workspaceScroll.setFitToHeight(true);
        workspaceScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        workspaceScroll.setMinSize(0, 0);
        setCenter(workspaceScroll);

        playback = new Timeline(new KeyFrame(Duration.millis(180), event -> {
            if (displayed == null || displayed.generation() >= history.size() - 1) {
                stopPlayback();
            } else {
                showGeneration(displayed.generation() + 1);
            }
        }));
        playback.setCycleCount(Animation.INDEFINITE);
        livePump = new AnimationTimer() {
            private long lastPulse;
            @Override public void handle(long now) {
                if (now - lastPulse >= 100_000_000L) {
                    lastPulse = now;
                    collectLiveGenerations();
                }
            }
        };
        runButton.setOnAction(event -> runGA());
        cancelButton.setOnAction(event -> cancelRun());
        resetButton.setOnAction(event -> reset());
        replayButton.setOnAction(event -> replay());
        pauseButton.setOnAction(event -> pauseOrResume());
        exportButton.setOnAction(event -> chooseExport());
        speed.valueProperty().addListener((observable, oldValue, newValue) -> playback.setRate(newValue.doubleValue()));
        scrubber.valueProperty().addListener((observable, oldValue, newValue) -> {
            if (!syncing && !busy && !history.isEmpty()) {
                stopPlayback();
                showGeneration((int) Math.round(newValue.doubleValue()));
            }
        });
        table.getSelectionModel().selectedItemProperty().addListener((observable, oldValue, selected) -> {
            if (!syncing && !busy && selected != null) {
                stopPlayback();
                showGeneration(selected.generation());
            }
        });
        for (TextField field : inputs) {
            field.setOnAction(event -> runGA());
            field.textProperty().addListener((observable, oldValue, newValue) -> formEdited(field));
        }
        visualizer.widthProperty().addListener(observable -> draw());
        visualizer.heightProperty().addListener(observable -> draw());
        installTooltips();
        rebuildChart();
        updateControls();
        draw();
    }

    private Node buildControls() {
        VBox robotCard = card("Robot & target", "01");
        robotCard.getChildren().addAll(twoFields("a1 (units)", a1Field, "a2 (units)", a2Field),
                twoFields("Target X (units)", xField, "Target Y (units)", yField));
        FlowPane examples = new FlowPane(5, 5);
        for (double[] target : new double[][] {{1, 1}, {-.8, 1.2}, {1.2, -.6}}) {
            Button example = button(String.format(Locale.ROOT, "(%s, %s)", target[0], target[1]), "", "target-chip");
            example.setTooltip(new Tooltip("Load this target; press Run GA to search for its joint angles."));
            example.setOnAction(event -> { xField.setText(Double.toString(target[0])); yField.setText(Double.toString(target[1])); });
            example.disableProperty().bind(runButton.disabledProperty());
            examples.getChildren().add(example);
        }
        robotCard.getChildren().addAll(label("Try a target", "field-hint"), examples);

        VBox gaCard = card("Genetic algorithm", "02");
        seedField.setPromptText("Leave blank for a random seed");
        gaCard.getChildren().addAll(twoFields("Population", populationField, "Generation limit", generationsField),
                twoFields("Crossover rate", crossoverField, "Mutation / gene", mutationField),
                field("Random seed", seedField),
                wrapped("Angles −180° to 180° · tournament 3 · elites 2\nTarget error < 0.01 units", "field-hint"));
        VBox form = new VBox(12, robotCard, gaCard);
        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("form-scroll");
        HBox primaryActions = new HBox(8, runButton, cancelButton);
        HBox.setHgrow(runButton, Priority.ALWAYS);
        runButton.setMaxWidth(Double.MAX_VALUE);
        resetButton.setMaxWidth(Double.MAX_VALUE);
        VBox actions = new VBox(8, progress, primaryActions, resetButton, statusDetail);
        actions.setPadding(new Insets(12, 2, 0, 2));
        BorderPane controls = new BorderPane(scroll);
        controls.setBottom(actions);
        controls.setPrefWidth(270);
        controls.setId("ik-sidebar");
        controls.setMinWidth(250);
        controls.setMaxWidth(270);
        BorderPane.setMargin(controls, new Insets(0, 14, 0, 0));
        return controls;
    }

    private Node buildWorkspace() {
        VBox workspace = card("Cartesian workspace", "");
        workspace.setId("ik-workspace-card");
        StackPane canvasPane = new StackPane(visualizer);
        canvasPane.setId("ik-canvas-pane");
        canvasPane.setMinSize(0, 190);
        canvasPane.setPrefSize(600, 320);
        visualizer.widthProperty().bind(canvasPane.widthProperty());
        visualizer.heightProperty().bind(canvasPane.heightProperty());
        VBox.setVgrow(canvasPane, Priority.ALWAYS);
        FlowPane legend = new FlowPane(14, 4,
                legendItem("Link 1", "#45d4ed"), legendItem("Link 2", "#fbbf24"),
                legendItem("Target", "#fb7185"), legendItem("Workspace bounds", "#647d96"));
        Label speedLabel = label("1.00×", "subtle-label");
        speed.setId("ik-speed");
        speed.setPrefWidth(90);
        speed.setMinWidth(55);
        speed.setMaxWidth(120);
        HBox.setHgrow(speed, Priority.ALWAYS);
        speed.valueProperty().addListener((observable, before, after) ->
                speedLabel.setText(String.format(Locale.ROOT, "%.2f×", after.doubleValue())));
        HBox replayControls = new HBox(8, replayButton, pauseButton, label("Speed", "subtle-label"), speed, speedLabel);
        replayControls.setAlignment(Pos.CENTER_LEFT);
        scrubber.setId("ik-scrubber");
        scrubber.setBlockIncrement(1);
        scrubber.setMaxWidth(Double.MAX_VALUE);
        poseLabel.setWrapText(true);
        workspace.getChildren().addAll(canvasPane, legend, replayControls, scrubber, poseLabel);
        workspace.setMinWidth(325);
        workspace.setPrefWidth(700);

        VBox results = card("Final results", "");
        results.setId("ik-results-card");
        HBox resultHeading = new HBox(8, label("Run results", "card-title"), new Region(), statusBadge);
        HBox.setHgrow(resultHeading.getChildren().get(1), Priority.ALWAYS);
        resultHeading.setAlignment(Pos.CENTER_LEFT);
        results.getChildren().setAll(resultHeading);
        resultStatus.getStyleClass().add("result-state");
        errorResult.getStyleClass().add("error-metric");
        results.getChildren().addAll(
                metricPair("Shoulder q1 (°)", q1Result, "Elbow q2 (°)", q2Result),
                metricPair("X (units)", xResult, "Y (units)", yResult),
                metricPair("Error (units)", errorResult, "Generation", generationResult),
                metricLine("Search time", timeResult), metricLine("Seed", seedResult), resultStatus);
        results.setSpacing(7);
        resultStatus.setWrapText(true);

        generationAxis.setLabel("Generation");
        generationAxis.setMinorTickVisible(false);
        errorAxis.setLabel("Error (units)");
        errorAxis.setForceZeroInRange(true);
        chart.setId("ik-chart");
        chart.setAnimated(false);
        chart.setCreateSymbols(false);
        chart.setMinSize(0, 140);
        chart.setPrefHeight(160);
        chart.setLegendVisible(true);
        chart.setLegendSide(javafx.geometry.Side.TOP);
        errorSeries.setName("Best error");
        thresholdSeries.setName("0.01 threshold");
        chart.getData().setAll(List.of(errorSeries, thresholdSeries));
        VBox chartCard = card("Convergence", "");
        chartCard.setId("ik-chart-card");
        chartCard.getChildren().add(chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
        chartCard.setMinWidth(0);
        VBox summary = new VBox(12, results, chartCard);
        summary.setMinWidth(270);
        summary.setPrefWidth(290);
        summary.setMaxWidth(320);
        VBox.setVgrow(chartCard, Priority.ALWAYS);
        HBox workspaceRow = new HBox(12, workspace, summary);
        workspaceRow.setId("ik-workspace-row");
        HBox.setHgrow(workspace, Priority.ALWAYS);
        workspaceRow.setMinHeight(Region.USE_COMPUTED_SIZE);
        workspaceRow.setPrefHeight(490);

        table.setId("ik-history");
        table.setPlaceholder(wrapped("Run a search to inspect every recorded generation. Select a row to view its pose.", "field-hint"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setMinSize(0, 90);
        table.setPrefHeight(150);
        table.setFixedCellSize(30);
        table.getColumns().setAll(List.of(column("Generation", GenerationResult::generation, 0, 90),
                column("q1 (°)", GenerationResult::q1, 3, 120), column("q2 (°)", GenerationResult::q2, 3, 120),
                column("X (units)", GenerationResult::endEffectorX, 4, 140),
                column("Y (units)", GenerationResult::endEffectorY, 4, 140), column("Error (units)", GenerationResult::error, 6, 140)));
        SortedList<GenerationResult> sorted = new SortedList<>(history);
        sorted.comparatorProperty().bind(table.comparatorProperty());
        table.setItems(sorted);
        VBox tableCard = card("Generation history", "");
        tableCard.setId("ik-history-card");
        Region gap = new Region(); HBox.setHgrow(gap, Priority.ALWAYS);
        HBox historyHeading = new HBox(12, label("Generation history", "card-title"), rowCount, gap, exportButton);
        historyHeading.setAlignment(Pos.CENTER_LEFT);
        tableCard.getChildren().setAll(historyHeading, table);
        VBox.setVgrow(table, Priority.ALWAYS);
        tableCard.setMinWidth(0);
        tableCard.setMinHeight(150);
        tableCard.setPrefHeight(200);
        VBox content = new VBox(12, workspaceRow, tableCard);
        VBox.setVgrow(workspaceRow, Priority.ALWAYS);
        VBox.setVgrow(tableCard, Priority.SOMETIMES);
        content.setMinWidth(0);
        return content;
    }

    private void installTooltips() {
        String[] tips = {"Link 1 length in units; must be positive.", "Link 2 length in units; must be positive.",
                "Target Cartesian X coordinate in units.", "Target Cartesian Y coordinate in units.",
                "Chromosomes per generation: 3 to 10,000. Default 200.",
                "Maximum breeding generations: 0 to 100,000. Generation 0 is the initial population.",
                "Probability of uniform crossover, from 0 to 1.", "Perturbation probability per joint angle, from 0 to 1.",
                "Reproduce a run with a 64-bit integer seed, or leave blank for a random seed."};
        for (int i = 0; i < inputs.size(); i++) { inputs.get(i).setTooltip(new Tooltip(tips[i])); }
        runButton.setTooltip(new Tooltip("Search with the current settings. Success requires error strictly below 0.01 units."));
        cancelButton.setTooltip(new Tooltip("Stop the search safely and retain its completed generations."));
        resetButton.setTooltip(new Tooltip("Stop work, clear recorded data and restore the default configuration."));
        replayButton.setTooltip(new Tooltip("Replay actual best chromosomes from generation 0. No interpolated solutions."));
        pauseButton.setTooltip(new Tooltip("Pause or resume recorded-pose playback."));
        exportButton.setTooltip(new Tooltip("Save all recorded generations and the run configuration at full precision."));
        speed.setTooltip(new Tooltip("Replay speed, from 0.25× to 4×."));
        Tooltip.install(visualizer, new Tooltip("Dashed workspace bounds: |a1 - a2| to a1 + a2. Positive angles rotate counterclockwise."));
        scrubber.setTooltip(new Tooltip("Select an actual recorded generation. The table can also select a pose."));
        for (Label value : List.of(q1Result, q2Result, xResult, yResult, errorResult, generationResult, timeResult, seedResult)) {
            Tooltip tip = new Tooltip(); tip.textProperty().bind(value.textProperty()); value.setTooltip(tip);
        }
    }

    public void runGA() {
        if (busy || closed) {
            return;
        }
        if (exportTask != null) {
            exportTask.cancel(true);
            exportTask = null;
        }
        stopPlayback();
        clearRunData();
        try {
            double a1 = finite(a1Field, "Arm length a1");
            double a2 = finite(a2Field, "Arm length a2");
            double x = finite(xField, "Target X");
            double y = finite(yField, "Target Y");
            int population = integer(populationField, "Population", 3, 10000);
            int generations = integer(generationsField, "Generation limit", 0, 100000);
            double crossover = probability(crossoverField, "Crossover rate");
            double mutation = probability(mutationField, "Mutation rate");
            Long seed = null;
            if (!seedField.getText().isBlank()) {
                try { seed = Long.valueOf(seedField.getText().trim()); }
                catch (NumberFormatException invalid) { throw fieldError(seedField, "Seed must be a whole 64-bit integer, or blank."); }
            }
            currentRequest = new IKRunRequest(a1, a2, x, y,
                    new GAConfig(population, generations, crossover, mutation, 3, 2, -180, 180, .01, seed));
            displayRobot.setLengths(a1, a2);
            draw();
            if (!currentRequest.reachable()) {
                status("Unreachable", "unreachable", String.format(Locale.ROOT,
                        "Target is outside the workspace: %.6g ≤ distance ≤ %.6g.", Math.abs(a1 - a2), a1 + a2));
                resultStatus.setText("Unreachable target");
                return;
            }
            long runVersion = ++version;
            IKSolverTask task = new IKSolverTask(currentRequest);
            activeTask = task;
            busy = true;
            status("Searching", "running", "Searching for joint angles. You can cancel at any time.");
            resultStatus.setText("Best so far");
            task.setOnSucceeded(event -> {
                if (isCurrent(task, runVersion)) {
                    finish(task.getValue(), task.elapsedNanos());
                }
            });
            task.setOnFailed(event -> {
                if (isCurrent(task, runVersion)) {
                    busy = false;
                    livePump.stop();
                    status("Failed", "failed", "Search failed: " + task.getException().getMessage());
                    resultStatus.setText("Search failed");
                    updateControls();
                }
            });
            task.setOnCancelled(event -> {
                if (isCurrent(task, runVersion)) {
                    busy = false;
                    livePump.stop();
                    status("Cancelled", "cancelled", "The search was cancelled.");
                    updateControls();
                }
            });
            updateControls();
            livePump.start();
            executor.execute(task);
        } catch (IllegalArgumentException invalid) {
            status("Invalid input", "invalid", invalid.getMessage());
            resultStatus.setText("Invalid input");
            updateControls();
        }
    }

    private boolean isCurrent(IKSolverTask task, long runVersion) {
        return !closed && task == activeTask && version == runVersion;
    }

    private void collectLiveGenerations() {
        if (!busy || activeTask == null) {
            return;
        }
        List<GenerationResult> batch = activeTask.drainGenerations(500);
        if (!batch.isEmpty()) {
            history.addAll(batch);
            rebuildChart();
            showGeneration(history.size() - 1);
            updateMetrics(batch.get(batch.size() - 1), activeTask.elapsedNanos());
        }
        progress.setProgress(Math.max(0, activeTask.getProgress()));
    }

    private void finish(GAResult result, long nanos) {
        livePump.stop();
        activeTask.discardPending();
        busy = false;
        lastResult = result;
        elapsedNanos = nanos;
        syncing = true;
        history.setAll(result.history());
        syncing = false;
        rebuildChart();
        showGeneration(history.size() - 1);
        updateMetrics(result.best(), nanos);
        seedResult.setText(Long.toString(result.randomSeed()));
        switch (result.status()) {
            case CONVERGED -> {
                progress.setProgress(1);
                status("Converged", "converged", "Target reached with error strictly below 0.01. Replay or export the recorded history.");
                resultStatus.setText("Target reached");
            }
            case MAX_GENERATIONS -> {
                progress.setProgress(1);
                status("Not converged", "limit", "Generation limit reached. The displayed result is the best approximation, not a successful solution.");
                resultStatus.setText("Generation limit reached");
            }
            case CANCELLED -> {
                status("Cancelled", "cancelled", "Search cancelled. Completed generations are available for replay and export.");
                resultStatus.setText("Cancelled · partial result");
            }
        }
        updateControls();
    }

    public void cancelRun() {
        if (busy && activeTask != null) {
            activeTask.requestCancellation();
            cancelButton.setDisable(true);
            status("Cancelling", "running", "Stopping after the current generation; completed history will be retained.");
        }
    }

    public void reset() {
        version++;
        if (activeTask != null) {
            activeTask.requestCancellation();
            activeTask.cancel(true);
            activeTask.discardPending();
            activeTask = null;
        }
        if (exportTask != null) {
            exportTask.cancel(true);
            exportTask = null;
        }
        busy = false;
        livePump.stop();
        stopPlayback();
        updatingForm = true;
        String[] defaults = {"1.0", "1.0", "1.0", "1.0", "200", "2000", "0.8", "0.2", "42"};
        for (int i = 0; i < inputs.size(); i++) {
            inputs.get(i).setText(defaults[i]);
            inputs.get(i).getStyleClass().remove("invalid-field");
        }
        updatingForm = false;
        speed.setValue(1);
        table.getSortOrder().clear();
        previewRequest = new IKRunRequest(1, 1, 1, 1, GAConfig.defaults());
        clearRunData();
        status("Ready", "ready", "Set a target, then run the genetic search.");
    }

    private void clearRunData() {
        syncing = true;
        history.clear();
        scrubber.setMax(1);
        scrubber.setValue(0);
        syncing = false;
        currentRequest = null;
        lastResult = null;
        displayed = null;
        elapsedNanos = 0;
        progress.setProgress(0);
        for (Label metric : List.of(q1Result, q2Result, xResult, yResult, errorResult, generationResult, timeResult, seedResult)) {
            metric.setText("—");
        }
        resultStatus.setText("No run yet");
        poseLabel.setText("No recorded pose");
        rowCount.setText("0 generations");
        rebuildChart();
        draw();
        updateControls();
    }

    public void replay() {
        if (busy || history.isEmpty()) {
            return;
        }
        stopPlayback();
        showGeneration(0);
        if (history.size() > 1) {
            playback.setRate(speed.getValue());
            playback.playFromStart();
        }
        updateControls();
    }

    private void pauseOrResume() {
        if (playback.getStatus() == Animation.Status.RUNNING) {
            playback.pause();
        } else if (playback.getStatus() == Animation.Status.PAUSED) {
            playback.play();
        }
        updateControls();
    }

    private void stopPlayback() {
        playback.stop();
        updateControls();
    }

    private void showGeneration(int index) {
        if (history.isEmpty()) {
            return;
        }
        int actualIndex = Math.max(0, Math.min(index, history.size() - 1));
        displayed = history.get(actualIndex);
        displayRobot.setAngles(displayed.q1(), displayed.q2());
        syncing = true;
        scrubber.setMax(Math.max(1, history.size() - 1));
        scrubber.setValue(actualIndex);
        table.getSelectionModel().select(displayed);
        syncing = false;
        poseLabel.setText("Generation " + displayed.generation() + " / " + (history.size() - 1) + " · recorded best pose");
        rowCount.setText(history.size() + " generation" + (history.size() == 1 ? "" : "s"));
        draw();
    }

    private void draw() {
        IKRunRequest view = currentRequest == null ? previewRequest : currentRequest;
        displayRobot.setLengths(view.a1(), view.a2());
        visualizer.drawArm(displayRobot, view.targetX(), view.targetY(), displayed != null);
    }

    private void updateMetrics(GenerationResult best, long nanos) {
        q1Result.setText(number(best.q1(), 4) + "°");
        q2Result.setText(number(best.q2(), 4) + "°");
        xResult.setText(number(best.endEffectorX(), 5));
        yResult.setText(number(best.endEffectorY(), 5));
        errorResult.setText(number(best.error(), 8));
        generationResult.setText(best.generation() + " / " + currentRequest.config().maxGenerations());
        timeResult.setText(String.format(Locale.ROOT, "%.1f ms", nanos / 1_000_000.0));
    }

    private void rebuildChart() {
        int last = Math.max(1, history.size() - 1);
        generationAxis.setUpperBound(last);
        generationAxis.setTickUnit(Math.max(1, Math.ceil(last / 5.0)));
        List<XYChart.Data<Number, Number>> points = new java.util.ArrayList<>();
        int stride = Math.max(1, (int) Math.ceil(history.size() / 1000.0));
        for (int index = 0; index < history.size(); index += stride) {
            GenerationResult g = history.get(index);
            if (Double.isFinite(g.error())) {
                points.add(new XYChart.Data<>(g.generation(), g.error()));
            }
        }
        if (!history.isEmpty() && (history.size() - 1) % stride != 0) {
            GenerationResult g = history.get(history.size() - 1);
            if (Double.isFinite(g.error())) {
                points.add(new XYChart.Data<>(g.generation(), g.error()));
            }
        }
        errorSeries.getData().setAll(points);
        thresholdSeries.getData().setAll(List.of(new XYChart.Data<>(0, .01), new XYChart.Data<>(last, .01)));
    }

    private void updateControls() {
        inputs.forEach(field -> field.setDisable(busy));
        runButton.setDisable(busy || closed);
        cancelButton.setDisable(!busy);
        replayButton.setDisable(busy || history.isEmpty());
        boolean playing = playback != null && playback.getStatus() != Animation.Status.STOPPED;
        pauseButton.setDisable(busy || !playing);
        pauseButton.setText(playback != null && playback.getStatus() == Animation.Status.PAUSED ? "Resume" : "Pause");
        scrubber.setDisable(busy || history.isEmpty());
        speed.setDisable(busy || history.isEmpty());
        exportButton.setDisable(busy || lastResult == null || exportTask != null);
    }

    private void formEdited(TextField field) {
        field.getStyleClass().remove("invalid-field");
        if (updatingForm || busy) {
            return;
        }
        if (lastResult != null) {
            statusDetail.setText("Inputs changed. Run again to apply them; the view still shows the last run.");
            return;
        }
        try {
            previewRequest = new IKRunRequest(Double.parseDouble(a1Field.getText()), Double.parseDouble(a2Field.getText()),
                    Double.parseDouble(xField.getText()), Double.parseDouble(yField.getText()), GAConfig.defaults());
            currentRequest = null;
            draw();
        } catch (IllegalArgumentException incomplete) {
            // Incomplete typing is validated when the user presses Run GA.
        }
    }

    private void chooseExport() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export generation results");
        chooser.setInitialFileName("ik-generations.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
        File directory = new File("docs/results");
        if (directory.isDirectory()) {
            chooser.setInitialDirectory(directory);
        }
        File file = chooser.showSaveDialog(getScene().getWindow());
        if (file != null) {
            Path path = file.toPath();
            if (!file.getName().toLowerCase(Locale.ROOT).endsWith(".csv")) {
                path = Path.of(file.getPath() + ".csv");
            }
            exportCsv(path);
        }
    }

    public void exportCsv(Path path) {
        if (busy || lastResult == null || exportTask != null || closed) {
            return;
        }
        IKRunRequest request = currentRequest;
        GAResult result = lastResult;
        long nanos = elapsedNanos;
        long exportVersion = version;
        Task<Path> task = new Task<>() {
            @Override protected Path call() throws Exception {
                IKCsvExporter.write(path, request, result, nanos);
                return path;
            }
        };
        exportTask = task;
        task.setOnSucceeded(event -> {
            if (!closed && exportTask == task && version == exportVersion) {
                exportTask = null;
                statusDetail.setText("CSV exported: " + path.getFileName());
                updateControls();
            }
        });
        task.setOnFailed(event -> {
            if (!closed && exportTask == task && version == exportVersion) {
                exportTask = null;
                statusDetail.setText("CSV export failed: " + task.getException().getMessage());
                updateControls();
            }
        });
        updateControls();
        executor.execute(task);
    }

    private void status(String title, String type, String detail) {
        statusBadge.setText(title);
        statusBadge.getStyleClass().setAll("status-badge", "status-" + type);
        statusDetail.setText(detail);
        resultStatus.getStyleClass().setAll("metric-value", "result-state", "text-" + type);
    }

    public javafx.beans.property.ReadOnlyStringProperty statusMessageProperty() { return statusDetail.textProperty(); }

    public GAResult getLastResult() { return lastResult; }
    public IKRunRequest getCurrentRequest() { return currentRequest; }
    public GenerationResult getDisplayedGeneration() { return displayed; }
    public boolean isRunning() { return busy; }
    public boolean isExporting() { return exportTask != null; }

    @Override public void close() {
        closed = true;
        version++;
        livePump.stop();
        playback.stop();
        if (activeTask != null) {
            activeTask.requestCancellation();
            activeTask.cancel(true);
        }
        if (exportTask != null) {
            exportTask.cancel(true);
        }
        executor.shutdownNow();
    }

    private static TextField input(String id, String value) {
        TextField field = new TextField(value);
        field.setId(id);
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Button button(String text, String id, String style) {
        Button button = new Button(text);
        if (!id.isEmpty()) { button.setId(id); }
        button.getStyleClass().add(style);
        return button;
    }

    private static Label label(String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }

    private static Label metric(String text, String id) {
        Label label = label(text, "metric-value");
        label.setId(id);
        label.setMinWidth(0);
        return label;
    }

    private static Label wrapped(String text, String style) {
        Label label = label(text, style);
        label.setWrapText(true);
        return label;
    }

    private static HBox legendItem(String title, String color) {
        javafx.scene.shape.Circle dot = new javafx.scene.shape.Circle(3, javafx.scene.paint.Color.web(color));
        HBox item = new HBox(5, dot, label(title, "plot-legend"));
        item.setAlignment(Pos.CENTER_LEFT);
        return item;
    }

    private static VBox card(String title, String index) {
        Label heading = label(title, "card-title");
        VBox card = new VBox(10, index.isEmpty() ? heading : new HBox(9, label(index, "section-number"), heading));
        card.getStyleClass().add("ik-card");
        card.setPadding(new Insets(12));
        return card;
    }

    private static VBox field(String caption, Node input) {
        Label heading = label(caption, "field-label");
        heading.setLabelFor(input);
        return new VBox(4, heading, input);
    }

    private static HBox twoFields(String first, Node firstInput, String second, Node secondInput) {
        VBox left = field(first, firstInput);
        VBox right = field(second, secondInput);
        left.setMinWidth(0);
        right.setMinWidth(0);
        left.setPrefWidth(120);
        right.setPrefWidth(120);
        HBox.setHgrow(left, Priority.ALWAYS);
        HBox.setHgrow(right, Priority.ALWAYS);
        return new HBox(9, left, right);
    }

    private static HBox metricPair(String first, Label firstValue, String second, Label secondValue) {
        return twoFields(first, firstValue, second, secondValue);
    }

    private static HBox metricLine(String caption, Label value) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        value.getStyleClass().add("compact-metric");
        value.setMaxWidth(190);
        HBox row = new HBox(7, label(caption, "field-label"), spacer, value);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static TableColumn<GenerationResult, Number> column(String title,
            Function<GenerationResult, Number> getter, int decimals, double width) {
        TableColumn<GenerationResult, Number> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setMinWidth(45);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(getter.apply(cell.getValue())));
        column.setCellFactory(ignored -> new TableCell<>() {
            @Override protected void updateItem(Number value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty || value == null ? null : number(value.doubleValue(), decimals));
                setAlignment(Pos.CENTER_RIGHT);
            }
        });
        return column;
    }

    private static double finite(TextField field, String name) {
        try {
            double value = Double.parseDouble(field.getText().trim());
            if (!Double.isFinite(value)) { throw new NumberFormatException(); }
            return value;
        } catch (NumberFormatException invalid) {
            throw fieldError(field, name + " must be a finite number.");
        }
    }

    private static int integer(TextField field, String name, int min, int max) {
        try {
            int value = Integer.parseInt(field.getText().trim());
            if (value < min || value > max) { throw new NumberFormatException(); }
            return value;
        } catch (NumberFormatException invalid) {
            throw fieldError(field, name + " must be a whole number between " + min + " and " + max + ".");
        }
    }

    private static double probability(TextField field, String name) {
        double value = finite(field, name);
        if (value < 0 || value > 1) { throw fieldError(field, name + " must be between 0 and 1."); }
        return value;
    }

    private static IllegalArgumentException fieldError(TextField field, String message) {
        if (!field.getStyleClass().contains("invalid-field")) { field.getStyleClass().add("invalid-field"); }
        field.requestFocus();
        return new IllegalArgumentException(message);
    }

    private static String number(double value, int decimals) {
        if (!Double.isFinite(value)) { return "∞"; }
        if (value != 0 && (Math.abs(value) >= 100000 || Math.abs(value) < Math.pow(10, -decimals))) {
            return String.format(Locale.ROOT, "%.3g", value);
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }
}
