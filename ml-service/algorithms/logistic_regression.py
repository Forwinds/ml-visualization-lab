from math import exp, log1p


LEARNING_RATE = 0.8


def sigmoid(value):
    if value >= 0:
        return 1 / (1 + exp(-value))
    exponential = exp(value)
    return exponential / (1 + exponential)


def metrics(samples, model):
    wx, wy, bias = model
    loss = 0.0
    correct = 0
    for (x, y), label in samples:
        score = wx * x + wy * y + bias
        signed_error = score if label == 0 else -score
        loss += max(0, signed_error) + log1p(exp(-abs(signed_error)))
        correct += (score >= 0) == label
    return loss / len(samples), correct / len(samples)


def train_logistic(samples, steps):
    # Replaying the same number of full-batch updates makes step and save agree.
    model = (0.0, 0.0, 0.0)
    scale = LEARNING_RATE / len(samples)
    for _ in range(steps):
        previous = model
        wx, wy, bias = previous
        gradient_x = gradient_y = gradient_bias = 0.0
        for (x, y), label in samples:
            error = sigmoid(wx * x + wy * y + bias) - label
            gradient_x += error * x
            gradient_y += error * y
            gradient_bias += error
        model = (wx - scale * gradient_x, wy - scale * gradient_y, bias - scale * gradient_bias)

    previous_loss, _ = metrics(samples, previous)
    loss, accuracy = metrics(samples, model)
    return dict(model=dict(zip(('wx', 'wy', 'bias'), model)),
                previousModel=dict(zip(('wx', 'wy', 'bias'), previous)),
                loss=loss, previousLoss=previous_loss, accuracy=accuracy)
