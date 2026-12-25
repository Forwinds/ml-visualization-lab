from algorithms.geometry import squared_distance


def propagate(points, labels, k, class_count, scores):
    anchors = [tuple(float(category == label) for category in range(class_count)) for label in range(class_count)]
    unmarked = (0.0,) * class_count
    previous = [
        anchors[label] if label is not None else scores[index] if scores is not None else unmarked
        for index, label in enumerate(labels)
    ]
    neighbors = []
    next_scores = []
    for index, (point, label) in enumerate(zip(points, labels)):
        candidates = (other for other in range(len(points)) if other != index)
        nearest = sorted(candidates, key=lambda other: squared_distance(point, points[other]))[:k]
        neighbors.append(nearest)
        if label is not None:
            next_scores.append(anchors[label])
        else:
            next_scores.append(tuple(
                sum(previous[other][category] for other in nearest) / k for category in range(class_count)
            ))

    return {
        "scores": [{"values": score} for score in next_scores],
        "neighbors": neighbors,
        "converged": all(abs(value - old_value) <= 1e-6
                         for score, old_score in zip(next_scores, previous)
                         for value, old_value in zip(score, old_score)),
    }
