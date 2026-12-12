
# SCARA Robot Simulator

## CSC4702 - Robotic System Development

**Assignment 1: Forward and Inverse Kinematics**

Universiti Putra Malaysia (UPM)  
Semester I 2026/2027  
Submission Deadline: 1 January 2027

## Project Overview

This project implements a 2D SCARA robotic arm simulator
using Java and JavaFX.

The application demonstrates Forward Kinematics through
homogeneous transformation matrices and Inverse Kinematics
through a custom Genetic Algorithm.

All kinematics calculations are implemented manually
without external robotics libraries or built-in
kinematics solvers.

## Technologies Used

- Java 17
- JavaFX 17
- Apache Maven
- Visual Studio Code
- Git and GitHub

## Project Progress

### Part A - Forward Kinematics

- [x] Homogeneous transformation matrices
- [x] Custom matrix multiplication
- [x] Robot arm model
- [x] JavaFX visualization
- [x] Interactive arm length inputs
- [x] Interactive joint angle inputs
- [x] Joint and end-effector calculations
- [x] Smooth motion animation
- [x] Reverse Motion functionality
- [x] Reset functionality
- [x] Input validation
- [x] Functional testing
- [x] UML class diagram draft
- [x] Part A report draft
- [ ] Final documentation review

### Part B - Inverse Kinematics

- [ ] Chromosome representation
- [ ] Genetic Algorithm implementation
- [ ] Euclidean distance fitness function
- [ ] Tournament selection
- [ ] Crossover
- [ ] Mutation
- [ ] Generation-by-generation output
- [ ] Target coordinate input interface
- [ ] Three test cases with error below 0.01
- [ ] Convergence analysis
- [ ] Part B report

### Final Submission

- [ ] Final UML class diagram
- [ ] Complete assignment report
- [ ] Output screenshots
- [ ] Demo video
- [ ] Source code submission

## Project Structure

```text
KinematicsAssignment/
├── src/main/java/com/robotics/
│   ├── MainApp.java
│   ├── MatrixUtils.java
│   ├── RobotArm2D.java
│   ├── ArmVisualizer.java
│   ├── TestMatrix.java
│   └── TestRobot.java
├── .gitignore
├── pom.xml
└── README.md
```

## Class Responsibilities

| Class | Responsibility |
|---|---|
| MainApp | GUI and animation control |
| MatrixUtils | Transformation and matrix calculations |
| RobotArm2D | Forward Kinematics calculations |
| ArmVisualizer | Robotic arm visualization |
| TestMatrix | Matrix calculation testing |
| TestRobot | Robot model testing |

## How to Run

### Prerequisites

- Java Development Kit 17
- Apache Maven
- Git

### Verify Installation

```bash
java -version
mvn -version
```

### Launch Application

```bash
mvn clean javafx:run
```

## Part A Test Results

Both arm lengths are set to 1 unit.

| q1 | q2 | End-effector X | End-effector Y | Result |
|---|---|---|---|---|
| 30 | 60 | 0.8660 | 1.5000 | Pass |
| 90 | 0 | 0.0000 | 2.0000 | Pass |
| 0 | 90 | 1.0000 | 1.0000 | Pass |
| 0 | 0 | 2.0000 | 0.0000 | Pass |

Additional successful tests include reverse motion,
animation cancellation, reset and invalid input handling.

## Assignment Compliance

All Forward Kinematics calculations are implemented
manually using Java.

JavaFX is used for graphical visualization, animation
and user interaction.

No built-in robotics kinematics or inverse kinematics
solvers are used in the reviewed Part A implementation.

## Team Members

- Add team member names here.

## Current Status

Part A programming is completed and tested.

Part A documentation is under final review.

Part B development has not started.
