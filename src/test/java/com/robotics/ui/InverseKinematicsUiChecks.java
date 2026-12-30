package com.robotics.ui;

import com.robotics.app.MainApp;
import com.robotics.ga.GAResult;
import com.robotics.ga.GenerationResult;
import com.robotics.kinematics.RobotArm2D;

import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.control.*;
import javafx.scene.image.WritableImage;
import javafx.stage.Stage;

/** Native JavaFX integration tests; no TestFX, external solver or UI-testing dependency. */
public final class InverseKinematicsUiChecks {

    private static final List<String> outcomes = new ArrayList<>();
    private static final List<String> layouts = new ArrayList<>(List.of("tab,window_width,window_height,scene_width,scene_height,page_width,page_height,viewport_width,viewport_height,plot_width,plot_height"));
    private static final List<String> snapshots = new ArrayList<>();
    private static int assertions;
    private static int failures;
    private static MainApp app;
    private static Stage stage;
    private static InverseKinematicsPane pane;
    private static Path output;

    @FunctionalInterface private interface Check { void run() throws Exception; }

    public static void main(String[] args) throws Exception {
        output = (args.length == 0 ? Path.of("docs/results") : Path.of(args[0])).toAbsolutePath();
        Files.createDirectories(output);
        if (Boolean.getBoolean("robotics.launchSmoke")) {
            checkApplicationLaunch();
            return;
        }
        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); started.countDown(); });
        if (!started.await(10, TimeUnit.SECONDS)) { throw new AssertionError("Toolkit did not start"); }
        try {
            fx(() -> {
                app = new MainApp();
                stage = new Stage();
                app.start(stage);
                stage.setWidth(1400);
                stage.setHeight(940);
                stage.getScene().getRoot().applyCss();
                stage.getScene().getRoot().layout();
                pane = (InverseKinematicsPane) stage.getScene().lookup("#inverse-kinematics-pane");
                return null;
            });
            test("Two tabs and original Part A calculate/reverse/reset", InverseKinematicsUiChecks::testPartA);
            fx(() -> { tabs().getSelectionModel().select(1); return null; });
            test("IK convergence, complete table and threshold chart", InverseKinematicsUiChecks::testConvergence);
            test("Recorded-pose replay, pause/resume, speed and scrubbing", InverseKinematicsUiChecks::testPlayback);
            test("Sorting history preserves replay order", InverseKinematicsUiChecks::testSortedHistory);
            test("Full-precision CSV export and original target snapshot", InverseKinematicsUiChecks::testExport);
            test("Responsive background search and retained cancellation history", InverseKinematicsUiChecks::testCancellation);
            test("Reset invalidates a running worker and permits a fresh run", InverseKinematicsUiChecks::testResetRace);
            test("Unreachable outer/inner targets are distinct from invalid input", InverseKinematicsUiChecks::testValidation);
            test("Generation limit reports non-convergence", InverseKinematicsUiChecks::testGenerationLimit);
            test("Long histories retain every row while chart sampling preserves actual data", InverseKinematicsUiChecks::testLongHistory);
            test("Blank seed reports the actual generated seed", InverseKinematicsUiChecks::testRandomSeed);
            test("Reachable boundary and unequal lengths", InverseKinematicsUiChecks::testBoundary);
            test("Laptop resolutions, scalable plots and accessible scroll panels", InverseKinematicsUiChecks::testCompactLayout);
            test("Three functional IK presets and configuration tooltips", InverseKinematicsUiChecks::testPresets);
            fx(() -> { pane.reset(); pane.runGA(); return null; });
            awaitIdle();
            fx(() -> { stage.setWidth(1400); stage.setHeight(940); return null; });
            Thread.sleep(150);
            snapshot("ik-workspace.png");
        } finally {
            fx(() -> { if (app != null) { app.stop(); } if (stage != null) { stage.close(); } return null; });
            Platform.exit();
            String report = "# JavaFX integration test report\n\n"
                    + "Outcome: **" + (failures == 0 ? "PASS" : "FAIL") + "**. " + assertions
                    + " assertions; " + failures + " failed groups. Java " + System.getProperty("java.version") + ".\n\n"
                    + String.join("\n", outcomes) + "\n\n"
                    + "Tests ran on the JavaFX application thread with the real MainApp, controls, Task workers and timelines. "
                    + "Each displayed pose was checked against a recorded chromosome and the existing FK model. "
                    + "The engine regression benchmark is reported separately.\n\n"
                    + "Screenshots successfully captured in this invocation: "
                    + snapshots.stream().distinct().map(file -> "[" + file + "](" + file + ")")
                            .collect(java.util.stream.Collectors.joining(", ")) + ".\n";
            Files.writeString(output.resolve("ui-test-report.md"), report, StandardCharsets.UTF_8);
            Files.write(output.resolve("ui-layout-results.csv"), layouts, StandardCharsets.UTF_8);
            System.out.println(report);
        }
        if (failures != 0) { throw new AssertionError(failures + " UI test groups failed"); }
    }

    private static void checkApplicationLaunch() throws Exception {
        AtomicBoolean observed = new AtomicBoolean();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread observer = new Thread(() -> {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
            while (!observed.get() && System.nanoTime() < deadline) {
                try {
                    Platform.runLater(() -> {
                        if (observed.get()) { return; }
                        Stage window = javafx.stage.Window.getWindows().stream()
                                .filter(w -> w instanceof Stage s && s.isShowing()
                                        && s.getTitle().equals("SCARA Kinematics Studio"))
                                .map(w -> (Stage) w).findFirst().orElse(null);
                        if (window != null && observed.compareAndSet(false, true)) {
                            try {
                                require(((TabPane) window.getScene().lookup("#kinematics-tabs")).getTabs().size() == 2,
                                        "Application entry point did not create both tabs");
                                require(window.getScene().getStylesheets().stream().anyMatch(url -> url.endsWith("robotics.css")),
                                        "Application stylesheet was not loaded");
                            } catch (Throwable error) {
                                failure.set(error);
                            } finally {
                                Platform.exit();
                            }
                        }
                    });
                } catch (IllegalStateException notStarted) {
                    // Application.launch has not initialized the toolkit yet.
                }
                try { Thread.sleep(50); } catch (InterruptedException interrupted) { return; }
            }
            if (!observed.get()) {
                System.err.println("FAIL: application launch timed out");
                System.exit(1);
            }
        }, "application-launch-observer");
        observer.setDaemon(true);
        observer.start();
        MainApp.main(new String[0]);
        require(observed.get() && failure.get() == null, "Application launch failed: " + failure.get());
        String message = "PASS: MainApp.main started the real Application lifecycle, loaded both tabs and CSS, "
                + "and exited normally through Application.stop. " + assertions + " assertions.\n";
        Files.writeString(output.resolve("launch-smoke.txt"), message, StandardCharsets.UTF_8);
        System.out.print(message);
    }

    private static void testPartA() throws Exception {
        fx(() -> {
            require(tabs().getTabs().size() == 2, "Expected exactly two tabs");
            require(tabs().getTabs().get(0).getText().equals("Forward Kinematics"), "FK tab missing");
            require(tabs().getTabs().get(1).getText().equals("Inverse Kinematics"), "IK tab missing");
            require(pane != null && !pane.isRunning(), "IK pane not initialized");
            appInput("q1Field", "90"); appInput("q2Field", "0");
            fkButton("Calculate & Draw").fire();
            return null;
        });
        await(() -> fx(() -> !(Boolean) appField("isAnimating")));
        fx(() -> { assertFkPose(90, 0); fkButton("Reverse Motion").fire(); return null; });
        await(() -> fx(() -> !(Boolean) appField("isAnimating")));
        fx(() -> {
            assertFkPose(30, 60);
            appInput("a1Field", "1.5"); appInput("a2Field", "0.75");
            appInput("q1Field", "-30"); appInput("q2Field", "120");
            fkButton("Calculate & Draw").fire();
            return null;
        });
        await(() -> fx(() -> !(Boolean) appField("isAnimating")));
        fx(() -> {
            RobotArm2D robot = (RobotArm2D) appField("robot");
            assertFkPose(-30, 120);
            require(robot.getA1() == 1.5 && robot.getA2() == .75, "Part A ignored link inputs");
            double[] joint = robot.getJointPosition(), end = robot.forwardKinematics();
            require(Math.abs(joint[0] - 1.5 * Math.sqrt(3) / 2) < 1e-12 && Math.abs(joint[1] + .75) < 1e-12,
                    "Part A elbow is wrong for unequal links");
            require(Math.abs(end[0] - joint[0]) < 1e-12 && Math.abs(end[1]) < 1e-12,
                    "Part A end effector is wrong for negative angles");
            fkButton("Reverse Motion").fire(); return null;
        });
        await(() -> fx(() -> !(Boolean) appField("isAnimating")));
        fx(() -> {
            assertFkPose(30, 60);
            RobotArm2D robot = (RobotArm2D) appField("robot");
            require(robot.getA1() == 1 && robot.getA2() == 1, "Reverse did not restore previous link lengths");
            appInput("q1Field", "180"); fkButton("Calculate & Draw").fire(); fkButton("Reset").fire();
            return null;
        });
        Thread.sleep(1300);
        fx(() -> {
            assertFkPose(0, 0);
            appInput("a1Field", "NaN"); fkButton("Calculate & Draw").fire();
            require(((Label) appField("statusLabel")).getText().contains("finite"), "Part A finite validation changed");
            fkButton("Reset").fire();
            return null;
        });
        for (String[] invalid : new String[][] {{"a1Field", "0"}, {"a2Field", "-1"},
                {"q1Field", "abc"}, {"q2Field", "Infinity"}}) {
            fx(() -> {
                fkButton("Reset").fire(); appInput(invalid[0], invalid[1]); fkButton("Calculate & Draw").fire();
                require(!(Boolean) appField("isAnimating"), "Invalid FK input started an animation");
                assertFkPose(0, 0);
                require(((Label) appField("statusLabel")).getStyleClass().contains("text-error"), "FK validation lacks an error status");
                fkButton("Reset").fire(); return null;
            });
        }
        snapshot("fk-workspace.png");
    }

    private static void testConvergence() throws Exception {
        fx(() -> { pane.reset(); pane.runGA(); return null; });
        awaitIdle();
        fx(() -> {
            GAResult result = pane.getLastResult();
            require(result != null && result.converged(), "Default target did not converge");
            require(result.best().error() < .01, "Error threshold not met");
            require(label("ik-status").getText().equals("Converged"), "Success status missing");
            require(table().getItems().size() == result.history().size(), "Table dropped generation records");
            LineChart<?, ?> chart = (LineChart<?, ?>) pane.lookup("#ik-chart");
            require(chart.getData().size() == 2, "Error or threshold series missing");
            require(chart.getData().get(1).getData().stream().allMatch(point -> ((Number) point.getYValue()).doubleValue() == .01),
                    "Threshold must be 0.01");
            assertDisplayed();
            require(!button("ik-export").isDisabled() && !button("ik-replay").isDisabled(), "Result controls unavailable");
            require(label("ik-result-seed").getText().equals("42"), "Actual seed missing");
            require(Math.abs(Double.parseDouble(label("ik-result-q1").getText().replace("°", "")) - result.best().q1()) < .000051,
                    "Final q1 metric differs from the actual result");
            require(Math.abs(Double.parseDouble(label("ik-result-x").getText()) - result.best().endEffectorX()) < .0000051,
                    "Final X metric differs from the actual result");
            require(Math.abs(Double.parseDouble(label("ik-result-error").getText()) - result.best().error()) < .0000000051,
                    "Final error metric differs from the actual result");
            for (GenerationResult generation : result.history()) {
                Number[] expected = {generation.generation(), generation.q1(), generation.q2(),
                        generation.endEffectorX(), generation.endEffectorY(), generation.error()};
                for (int column = 0; column < expected.length; column++) {
                    require(((Number) table().getColumns().get(column).getCellData(generation)).doubleValue() == expected[column].doubleValue(),
                            "Generation table contains a fabricated or mismatched value");
                }
                table().getSelectionModel().select(generation);
                assertDisplayed();
            }
            return null;
        });
    }

    private static void testPlayback() throws Exception {
        fx(() -> { button("ik-replay").fire(); return null; });
        await(() -> fx(() -> pane.getDisplayedGeneration().generation() > 0));
        int paused = fx(() -> { button("ik-pause").fire(); return pane.getDisplayedGeneration().generation(); });
        Thread.sleep(350);
        fx(() -> {
            require(pane.getDisplayedGeneration().generation() == paused, "Pause did not hold a pose");
            require(button("ik-pause").getText().equals("Resume"), "Resume label missing");
            assertDisplayed();
            ((Slider) pane.lookup("#ik-speed")).setValue(2);
            button("ik-pause").fire();
            return null;
        });
        await(() -> fx(() -> pane.getDisplayedGeneration().generation() > paused));
        fx(() -> {
            int middle = pane.getLastResult().history().size() / 2;
            ((Slider) pane.lookup("#ik-scrubber")).setValue(middle);
            require(pane.getDisplayedGeneration().generation() == middle, "Scrubbing picked the wrong generation");
            assertDisplayed();
            return null;
        });
    }

    private static void testSortedHistory() throws Exception {
        fx(() -> {
            TableView<GenerationResult> table = table();
            TableColumn<GenerationResult, ?> gen = table.getColumns().get(0);
            gen.setSortType(TableColumn.SortType.DESCENDING);
            table.getSortOrder().setAll(List.of(gen));
            table.sort();
            require(table.getItems().get(0).generation() == pane.getLastResult().best().generation(), "Descending sort failed");
            table.getSelectionModel().select(table.getItems().stream().filter(g -> g.generation() == 0).findFirst().orElseThrow());
            require(pane.getDisplayedGeneration().generation() == 0, "Sorted row selection picked the wrong pose");
            assertDisplayed();
            table.getSortOrder().clear();
            return null;
        });
    }

    private static void testExport() throws Exception {
        Path destination = output.resolve("ui-export.csv");
        GAResult before = fx(() -> pane.getLastResult());
        fx(() -> { input("ik-target-x", "-0.8"); pane.exportCsv(destination); return null; });
        await(() -> fx(() -> !pane.isExporting()));
        List<String> lines = Files.readAllLines(destination, StandardCharsets.UTF_8);
        require(lines.size() == before.history().size() + 1, "CSV dropped generations");
        for (int i = 1; i < lines.size(); i++) {
            String[] values = lines.get(i).split(",");
            GenerationResult g = before.history().get(i - 1);
            require(Double.parseDouble(values[1]) == g.q1() && Double.parseDouble(values[5]) == g.error(), "CSV lost precision");
            require(values[8].equals("1.0") && values[9].equals("1.0"), "Edited form corrupted the run's target snapshot");
        }
    }

    private static void testCancellation() throws Exception {
        fx(() -> { hardSearch(); return null; });
        long start = System.nanoTime();
        fx(() -> {
            require(pane.isRunning(), "Expected a running background task");
            require(button("ik-run").isDisabled() && !button("ik-cancel").isDisabled(), "Busy control state incorrect");
            return null;
        });
        require(System.nanoTime() - start < TimeUnit.SECONDS.toNanos(2), "FX thread blocked on the solver");
        fx(() -> { pane.cancelRun(); return null; });
        awaitIdle();
        fx(() -> {
            require(pane.getLastResult().status() == GAResult.Status.CANCELLED, "Cancellation reported another outcome");
            require(!pane.getLastResult().history().isEmpty(), "Cancellation discarded partial history");
            require(label("ik-status").getText().equals("Cancelled"), "Cancellation status missing");
            assertDisplayed();
            return null;
        });
    }

    private static void testResetRace() throws Exception {
        fx(() -> {
            hardSearch();
            pane.reset();
            require(!pane.isRunning() && pane.getLastResult() == null && table().getItems().isEmpty(), "Reset did not clear the run");
            require(pane.getDisplayedGeneration() == null && button("ik-export").isDisabled(), "Reset retained a pose/export");
            pane.runGA();
            return null;
        });
        awaitIdle();
        Thread.sleep(200);
        fx(() -> {
            require(pane.getLastResult().converged() && pane.getCurrentRequest().a1() == 1, "Stale worker overwrote the fresh run");
            require(pane.getLastResult().randomSeed() == 42, "Fresh run's seed changed");
            assertDisplayed();
            return null;
        });
    }

    private static void testValidation() throws Exception {
        fx(() -> {
            pane.reset(); input("ik-target-x", "2.5"); input("ik-target-y", "0"); pane.runGA();
            require(!pane.isRunning() && label("ik-status").getText().equals("Unreachable"), "Outer workspace not rejected");
            require(pane.getLastResult() == null && table().getItems().isEmpty(), "Unreachable point started a search");
            pane.reset(); input("ik-a1", "2"); input("ik-target-x", "0.5"); input("ik-target-y", "0"); pane.runGA();
            require(label("ik-status").getText().equals("Unreachable"), "Inner workspace not rejected");
            return null;
        });
        for (String[] invalid : new String[][] {{"ik-a1", "0"}, {"ik-target-x", "NaN"}, {"ik-population", "abc"},
                {"ik-generations", "-1"}, {"ik-mutation", "1.1"}, {"ik-crossover", "-0.1"}, {"ik-seed", "bad"}}) {
            fx(() -> {
                pane.reset(); input(invalid[0], invalid[1]); pane.runGA();
                require(!pane.isRunning() && label("ik-status").getText().equals("Invalid input"), "Invalid input accepted: " + invalid[0]);
                return null;
            });
        }
    }

    private static void testGenerationLimit() throws Exception {
        fx(() -> { pane.reset(); input("ik-population", "3"); input("ik-generations", "0"); input("ik-seed", "1"); pane.runGA(); return null; });
        awaitIdle();
        fx(() -> {
            require(pane.getLastResult().status() == GAResult.Status.MAX_GENERATIONS, "Limit was reported as success");
            require(label("ik-status").getText().equals("Not converged"), "Non-convergence status missing");
            require(pane.getLastResult().history().size() == 1, "Generation-zero result missing");
            return null;
        });
    }

    private static void testRandomSeed() throws Exception {
        fx(() -> { pane.reset(); input("ik-seed", ""); pane.runGA(); return null; });
        awaitIdle();
        fx(() -> {
            require(pane.getLastResult().converged(), "Unseeded run failed");
            require(label("ik-result-seed").getText().equals(Long.toString(pane.getLastResult().randomSeed())), "Generated seed not shown");
            return null;
        });
    }

    private static void testLongHistory() throws Exception {
        fx(() -> {
            pane.reset();
            input("ik-a1", "1000000"); input("ik-a2", "1000000");
            input("ik-target-x", "1000000"); input("ik-target-y", "1000000");
            input("ik-population", "3"); input("ik-generations", "2000");
            input("ik-crossover", "0"); input("ik-mutation", "0"); input("ik-seed", "1");
            pane.runGA();
            return null;
        });
        awaitIdle();
        fx(() -> {
            GAResult result = pane.getLastResult();
            require(result.status() == GAResult.Status.MAX_GENERATIONS, "Expected deliberately stagnant run");
            require(result.history().size() == 2001 && table().getItems().size() == 2001, "Long history lost rows");
            LineChart<?, ?> chart = (LineChart<?, ?>) pane.lookup("#ik-chart");
            require(chart.getData().get(0).getData().size() <= 1001, "Chart did not bound rendering work");
            for (var point : chart.getData().get(0).getData()) {
                int generation = ((Number) point.getXValue()).intValue();
                require(((Number) point.getYValue()).doubleValue() == result.history().get(generation).error(),
                        "Sampled chart point is not recorded data");
            }
            assertDisplayed();
            return null;
        });
    }

    private static void testBoundary() throws Exception {
        fx(() -> { pane.reset(); input("ik-target-x", "2"); input("ik-target-y", "0"); pane.runGA(); return null; });
        awaitIdle();
        fx(() -> { require(pane.getLastResult().converged(), "Boundary run failed"); assertDisplayed();
            pane.reset(); input("ik-a1", "2"); input("ik-target-x", "1"); input("ik-target-y", "0"); pane.runGA(); return null; });
        awaitIdle();
        fx(() -> { require(pane.getLastResult().converged(), "Unequal lengths run failed"); assertDisplayed(); return null; });
    }

    private static void testCompactLayout() throws Exception {
        for (int[] size : new int[][] {{1280, 720}, {1366, 768}, {1440, 900}, {1024, 768}}) {
            for (int tabIndex = 0; tabIndex < 2; tabIndex++) {
                final int index = tabIndex;
                fx(() -> {
                    stage.setWidth(size[0]); stage.setHeight(size[1]);
                    tabs().getSelectionModel().select(index);
                    workspaceScroll(index).setVvalue(0);
                    return null;
                });
                Thread.sleep(160);
                snapshot("studio-" + (index == 0 ? "fk" : "ik") + "-" + size[0] + "x" + size[1] + ".png");
                fx(() -> {
                    Scene scene = stage.getScene(); scene.getRoot().applyCss(); scene.getRoot().layout();
                    ScrollPane scroll = workspaceScroll(index);
                    require(scroll.isFitToWidth() && scroll.isFitToHeight(), "Tab cannot adapt by scrolling");
                    Node page = tabs().getTabs().get(index).getContent();
                    require(scroll.getContent().getLayoutBounds().getWidth() <= scroll.getViewportBounds().getWidth() + 1,
                            "Page overflowed horizontally at " + size[0] + "x" + size[1]);
                    String prefix = index == 0 ? "fk" : "ik";
                    Node card = page.lookup("#" + prefix + "-workspace-card");
                    javafx.geometry.Bounds bounds = card.localToScene(card.getBoundsInLocal());
                    require(bounds.getMinX() >= 0 && bounds.getMaxX() <= scene.getWidth() + 1,
                            "Workspace extends beyond the window");
                    ArmVisualizer view = index == 0 ? (ArmVisualizer) appField("visualizer")
                            : (ArmVisualizer) reflected(pane, "visualizer");
                    require(view.getWidth() > 250 && view.getHeight() >= 190, "Plot is too small to read");
                    require(Math.abs(view.getWidth() - view.getParent().getLayoutBounds().getWidth()) < 1,
                            "Canvas did not resize to its container");
                    layouts.add(String.format(java.util.Locale.ROOT, "%s,%d,%d,%.1f,%.1f,%.1f,%.1f,%.1f,%.1f,%.1f,%.1f",
                            prefix, size[0], size[1], scene.getWidth(), scene.getHeight(), page.getLayoutBounds().getWidth(),
                            page.getLayoutBounds().getHeight(), scroll.getViewportBounds().getWidth(), scroll.getViewportBounds().getHeight(),
                            view.getWidth(), view.getHeight()));
                    if (index == 1) {
                        Node row = page.lookup("#ik-workspace-row");
                        Node history = page.lookup("#ik-history-card");
                        require(history.localToScene(0, 0).getY() >= row.localToScene(row.getBoundsInLocal()).getMaxY(),
                                "History is not below the workspace: bottom=" + row.localToScene(row.getBoundsInLocal()).getMaxY()
                                        + ", history=" + history.localToScene(0, 0).getY());
                        require(history.getBoundsInLocal().getWidth() >= row.getBoundsInLocal().getWidth() - 1,
                                "History is not full width");
                        require(button("ik-run").getTooltip() != null && ((Slider) pane.lookup("#ik-speed")).getTooltip() != null,
                                "Controls lack usage help");
                        require(label("ik-result-seed").getTooltip().getText().equals(label("ik-result-seed").getText()),
                                "Full metric value is unavailable in a tooltip");
                        javafx.geometry.Bounds runBounds = button("ik-run").localToScene(button("ik-run").getBoundsInLocal());
                        require(runBounds.getMinY() > 0 && runBounds.getMaxY() < scene.getHeight() - 28,
                                "Run button is outside the visible sidebar");
                    }
                    require(stage.getTitle().equals("SCARA Kinematics Studio"), "Window branding missing");
                    return null;
                });
                snapshot("studio-" + (index == 0 ? "fk" : "ik") + "-" + size[0] + "x" + size[1] + ".png");
                // Confirm the last panel is reachable when a compact viewport needs vertical scrolling.
                fx(() -> { workspaceScroll(index).setVvalue(1); return null; });
                Thread.sleep(80);
                fx(() -> {
                    ScrollPane scroll = workspaceScroll(index);
                    require(scroll.getVvalue() == 1, "Cannot scroll to the bottom of the page");
                    if (index == 1) {
                        Node history = pane.lookup("#ik-history-card");
                        require(history.localToScene(history.getBoundsInLocal()).getMaxY() < stage.getScene().getHeight(),
                                "Bottom history panel cannot be reached");
                    }
                    scroll.setVvalue(0); return null;
                });
            }
        }
        fx(() -> { tabs().getSelectionModel().select(1); return null; });
    }

    private static ScrollPane workspaceScroll(int tabIndex) {
        Parent page = (Parent) tabs().getTabs().get(tabIndex).getContent();
        return (ScrollPane) page.lookup(tabIndex == 0 ? "#fk-workspace-scroll" : "#ik-workspace-scroll");
    }

    private static void testPresets() throws Exception {
        for (int i = 0; i < 3; i++) {
            final int index = i;
            double[][] targets = {{1, 1}, {-.8, 1.2}, {1.2, -.6}};
            fx(() -> {
                pane.reset();
                List<Button> presets = pane.lookupAll(".target-chip").stream().map(node -> (Button) node)
                        .sorted(java.util.Comparator.comparingDouble(node -> node.localToScene(0, 0).getY() * 10000
                                + node.localToScene(0, 0).getX())).toList();
                require(presets.size() == 3, "Expected three preset targets");
                presets.get(index).fire();
                require(Double.parseDouble(((TextField) pane.lookup("#ik-target-x")).getText()) == targets[index][0]
                        && Double.parseDouble(((TextField) pane.lookup("#ik-target-y")).getText()) == targets[index][1],
                        "Preset did not load its target");
                require(((TextField) pane.lookup("#ik-seed")).getTooltip() != null, "Seed help missing");
                pane.runGA(); return null;
            });
            awaitIdle();
            fx(() -> {
                require(pane.getLastResult().converged(), "Preset run did not converge"); assertDisplayed();
                stage.setWidth(1440); stage.setHeight(900); workspaceScroll(1).setVvalue(0); return null;
            });
            Thread.sleep(150);
            snapshot("ik-target-" + (index + 1) + ".png");
        }
    }

    private static Object reflected(Object instance, String name) throws Exception {
        Field field = instance.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(instance);
    }

    private static void hardSearch() {
        pane.reset();
        input("ik-a1", "1000000"); input("ik-a2", "1000000");
        input("ik-target-x", "1000000"); input("ik-target-y", "1000000");
        input("ik-population", "10000"); input("ik-generations", "100000");
        pane.runGA();
    }

    private static void assertDisplayed() throws Exception {
        GenerationResult displayed = pane.getDisplayedGeneration();
        require(displayed != null && displayed.equals(pane.getLastResult().history().get(displayed.generation())), "Pose was not an actual recorded chromosome");
        Field field = InverseKinematicsPane.class.getDeclaredField("displayRobot");
        field.setAccessible(true);
        RobotArm2D robot = (RobotArm2D) field.get(pane);
        require(robot.getQ1() == displayed.q1() && robot.getQ2() == displayed.q2(), "Display interpolated or changed recorded angles");
        double[] point = robot.forwardKinematics();
        require(point[0] == displayed.endEffectorX() && point[1] == displayed.endEffectorY(), "Displayed FK differs from the record");
    }

    private static void assertFkPose(double q1, double q2) throws Exception {
        RobotArm2D robot = (RobotArm2D) appField("robot");
        require(robot.getQ1() == q1 && robot.getQ2() == q2, "Part A pose changed");
    }

    private static Object appField(String name) throws Exception {
        Field field = MainApp.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(app);
    }

    private static void appInput(String name, String text) throws Exception { ((TextField) appField(name)).setText(text); }
    private static void input(String id, String text) { ((TextField) pane.lookup("#" + id)).setText(text); }
    private static Button button(String id) { return (Button) pane.lookup("#" + id); }
    private static Label label(String id) { return (Label) pane.lookup("#" + id); }
    @SuppressWarnings("unchecked") private static TableView<GenerationResult> table() { return (TableView<GenerationResult>) pane.lookup("#ik-history"); }
    private static TabPane tabs() { return (TabPane) stage.getScene().lookup("#kinematics-tabs"); }
    private static Button fkButton(String text) {
        Parent root = (Parent) tabs().getTabs().get(0).getContent();
        return root.lookupAll(".button").stream().filter(node -> node instanceof Button b && b.getText().equals(text))
                .map(node -> (Button) node).findFirst().orElseThrow();
    }

    private static void snapshot(String file) throws Exception {
        WritableImage image = fx(() -> { Scene scene = stage.getScene(); scene.getRoot().applyCss(); scene.getRoot().layout(); return scene.snapshot(null); });
        BufferedImage buffered = new BufferedImage((int) image.getWidth(), (int) image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) { buffered.setRGB(x, y, image.getPixelReader().getArgb(x, y)); }
        }
        if (!ImageIO.write(buffered, "png", output.resolve(file).toFile())) {
            throw new java.io.IOException("No PNG writer available for " + file);
        }
        snapshots.add(file);
    }

    private static void test(String name, Check action) {
        try {
            action.run();
            outcomes.add("- PASS: " + name);
        } catch (Exception | AssertionError failure) {
            failures++;
            outcomes.add("- FAIL: " + name + " — " + failure);
            failure.printStackTrace();
        }
    }

    private static void require(boolean condition, String message) {
        assertions++;
        if (!condition) { throw new AssertionError(message); }
    }

    private static void awaitIdle() throws Exception { await(() -> fx(() -> !pane.isRunning())); }
    private static void await(Callable<Boolean> condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
        while (!condition.call()) {
            if (System.nanoTime() > deadline) { throw new AssertionError("Timed out waiting for UI state"); }
            Thread.sleep(25);
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> { try { result.complete(action.call()); } catch (Throwable failure) { result.completeExceptionally(failure); } });
        return result.get(12, TimeUnit.SECONDS);
    }
}
