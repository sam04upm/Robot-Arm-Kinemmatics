# Forward kinematics: conventions and worked example

## Implemented convention

`RobotArm2D` stores `a1`, `a2`, `q1` and `q2`. Lengths, coordinates and error use the same arbitrary workspace unit; angles are degrees. Positive rotation is counterclockwise in mathematical Cartesian coordinates. `q1` is relative to the base +X axis and `q2` is relative to link 1, so link 2's absolute orientation is `q1 + q2`. Screen Y is inverted only by `ArmVisualizer` when drawing.

The implementation uses 3x3 planar homogeneous transformations and column vectors. In `MatrixUtils.createTransform(q, a)`, `q` is converted with `Math.toRadians` and the returned matrix is:

```text
            [ cos(q)  -sin(q)  a*cos(q) ]
T(q, a)  =  [ sin(q)   cos(q)  a*sin(q) ]  = R(q) * Tx(a)
            [   0        0        1     ]
```

`RobotArm2D.getT1()` returns `T(q1,a1)`, `getT2()` returns `T(q2,a2)`, and `getFinalTransform()` explicitly multiplies `T1 * T2`. `getJointPosition()` extracts `T1[0][2]` and `T1[1][2]`; `forwardKinematics()` extracts the same translation entries from `T1*T2`. `MatrixUtils.multiply` computes each entry using its own three nested loops:

```text
C[i][j] = sum over k=0..2 of A[i][k] * B[k][j]
```

The following equations explain the product; the program still evaluates the matrices:

```text
joint X = a1*cos(q1)                 joint Y = a1*sin(q1)
end X   = a1*cos(q1) + a2*cos(q1+q2)
end Y   = a1*sin(q1) + a2*sin(q1+q2)
```

These are forward equations, not an inverse-kinematics solver. The GA calls the existing matrix-based FK implementation for every chromosome.

## Worked calculation: a1=a2=1, q1=30 degrees, q2=60 degrees

This is the actual example in `TestMatrix.main` and `TestRobot.main`. Let `r = sqrt(3)/2`, approximately `0.8660254037844386`.

```text
     [ r   -1/2   r   ]          [ 1/2  -r    1/2 ]
T1 = [ 1/2   r    1/2 ]     T2 = [  r   1/2    r  ]
     [ 0     0     1  ]          [  0    0     1  ]
```

Each entry of the product follows the row-by-column rule:

```text
C00 = r*(1/2) + (-1/2)*r + r*0        = 0
C01 = r*(-r) + (-1/2)*(1/2) + r*0     = -3/4 - 1/4 = -1
C02 = r*(1/2) + (-1/2)*r + r*1        = r

C10 = (1/2)*(1/2) + r*r + (1/2)*0     = 1/4 + 3/4 = 1
C11 = (1/2)*(-r) + r*(1/2) + (1/2)*0  = 0
C12 = (1/2)*(1/2) + r*r + (1/2)*1     = 1/4 + 3/4 + 1/2 = 3/2

C20 = 0*(1/2) + 0*r + 1*0             = 0
C21 = 0*(-r) + 0*(1/2) + 1*0          = 0
C22 = 0*(1/2) + 0*r + 1*1             = 1

          [ 0  -1    r  ]
T1 * T2 = [ 1   0   1.5 ]
          [ 0   0    1  ]
```

The predicted elbow is `(r,0.5)` and endpoint is `(r,1.5)`. The second link is vertical because its absolute angle is 90 degrees. Values theoretically equal to zero can have tiny floating-point residuals in Java.

## Comparison with recorded program output

The existing [TestMatrix output](results/audit/benchmark/part-a-testmatrix.txt) and [TestRobot output](results/audit/benchmark/part-a-testrobot.txt) were produced by executing the Java classes, not by this documentation generator. Their printed matrices use four digits after the decimal point:

```text
Final Transformation:
    0.0000    -1.0000     0.8660
    1.0000     0.0000     1.5000
    0.0000     0.0000     1.0000
```

| Quantity | Hand calculation | Actual console value, rounded by program |
|---|---|---|
| Elbow X | sqrt(3)/2 | 0.8660 |
| Elbow Y | 0.5 | 0.5000 |
| End X | sqrt(3)/2 | 0.8660 |
| End Y | 1.5 | 1.5000 |

`TestMatrix` and `TestRobot` are print demonstrations, not assertion suites. Automated matrix/FK checks are separately recorded in [benchmark checks](results/audit/benchmark/checks.csv), [GA/FK regression output](results/audit/benchmark/ga-checks.txt), [additional audit checks](results/audit/audit-checks.csv), and [JavaFX checks](results/audit/ui/ui-test-report.md). The additional audit recomputes poses with a fresh `RobotArm2D` and also checks forward trigonometric expressions; it never uses inverse equations.

## UI and validation

The FK tab accepts all four inputs, initially lengths 1/1 and angles 30/60. Calculation requires finite inputs, positive lengths and finite total length, saves the preceding pose and animates toward the requested angles. Reverse restores that preceding pose, including its lengths. Reset stops animation and restores lengths 1/1 and angles 0/0. These default states differ intentionally: startup shows the worked pose; reset shows the zero-angle pose.

`RobotArm2D` and `MatrixUtils` are small calculation utilities; their raw public setters and matrix method do not perform general-purpose shape or physical-input validation. Validation is supplied by the GUI and GA entry points. The matrix multiplication method specifically assumes 3x3 input arrays.
