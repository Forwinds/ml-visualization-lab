LEARNING_RATE = 0.2


def gradient_step(points, slope, intercept):
    slope_gradient = 0.0
    intercept_gradient = 0.0
    squared_error = 0.0

    for x, y in points:
        error = slope * x + intercept - y
        slope_gradient += error * x
        intercept_gradient += error
        squared_error += error**2

    # For mean squared error, both derivatives use the same factor of 2 / n.
    scale = 2 / len(points)
    next_slope = slope - LEARNING_RATE * scale * slope_gradient
    next_intercept = intercept - LEARNING_RATE * scale * intercept_gradient
    next_squared_error = sum((next_slope * x + next_intercept - y)**2 for x, y in points)

    return {
        "line": {"slope": next_slope, "intercept": next_intercept},
        "previousMse": squared_error / len(points),
        "mse": next_squared_error / len(points),
    }
