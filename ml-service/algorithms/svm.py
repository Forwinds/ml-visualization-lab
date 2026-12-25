def train_svm(samples, steps, penalty):
    wx = wy = bias = 0.0
    for step in range(steps):
        gradient_x, gradient_y, gradient_bias = wx, wy, 0.0
        for (x, y), label in samples:
            sign = 2 * label - 1
            if sign * (wx * x + wy * y + bias) < 1:
                gradient_x -= penalty * sign * x / len(samples)
                gradient_y -= penalty * sign * y / len(samples)
                gradient_bias -= penalty * sign / len(samples)
        rate = 0.4 / (1 + step * 0.04)
        wx -= rate * gradient_x
        wy -= rate * gradient_y
        bias -= rate * gradient_bias

    scores = [wx * x + wy * y + bias for (x, y), _ in samples]
    margins = [(2 * label - 1) * score for (_, label), score in zip(samples, scores)]
    hinge = sum(max(0, 1 - margin) for margin in margins) / len(samples)
    return dict(model=dict(wx=wx, wy=wy, bias=bias), scores=scores, margins=margins,
                metric=(wx * wx + wy * wy) / 2 + penalty * hinge, step=steps, finished=steps == 200)
