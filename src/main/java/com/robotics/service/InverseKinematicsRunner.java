package com.robotics.service;

import com.robotics.ga.GAConfig;
import com.robotics.ga.GAResult;
import com.robotics.ga.GeneticAlgorithm;

import java.util.Locale;
import java.util.Scanner;

/** Headless target input and generation output; no JavaFX or external solver is used. */
public final class InverseKinematicsRunner {

    private InverseKinematicsRunner() { }

    public static void main(String[] args) {
        try {
            String[] inputs = args;
            if (args.length == 0) {
                Scanner scanner = new Scanner(System.in);
                System.out.println("Enter a1 a2 targetX targetY [seed]:");
                inputs = scanner.nextLine().trim().split("\\s+");
            }
            if (inputs.length != 4 && inputs.length != 5) {
                throw new IllegalArgumentException("Usage: InverseKinematicsRunner a1 a2 targetX targetY [seed]");
            }

            double a1 = Double.parseDouble(inputs[0]);
            double a2 = Double.parseDouble(inputs[1]);
            double targetX = Double.parseDouble(inputs[2]);
            double targetY = Double.parseDouble(inputs[3]);
            Long seed = inputs.length == 5 ? Long.valueOf(inputs[4]) : null;
            GeneticAlgorithm ga = new GeneticAlgorithm(GAConfig.defaults().withSeed(seed));

            System.out.println("generation,q1_degrees,q2_degrees,end_x,end_y,error");
            GAResult result = ga.solve(a1, a2, targetX, targetY,
                    generation -> System.out.printf(Locale.ROOT, "%d,%.10f,%.10f,%.10f,%.10f,%.10f%n",
                            generation.generation(), generation.q1(), generation.q2(),
                            generation.endEffectorX(), generation.endEffectorY(), generation.error()),
                    () -> false);
            System.out.printf(Locale.ROOT, "# status=%s seed=%d final_generation=%d error=%.10f%n",
                    result.status(), result.randomSeed(), result.best().generation(), result.best().error());
            if (!result.converged()) {
                System.err.println("Target accuracy was not achieved; best result is an approximation.");
                System.exit(1);
            }
        } catch (IllegalArgumentException | java.util.NoSuchElementException exception) {
            System.err.println(exception.getMessage());
            System.exit(2);
        }
    }
}
