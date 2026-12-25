from algorithms.geometry import squared_distance


def cluster_step(points, centers):
    # The first center wins ties, so the same input always yields the same step.
    assignments = []
    groups = [[] for _ in centers]
    for point in points:
        cluster = min(range(len(centers)), key=lambda index: squared_distance(point, centers[index]))
        assignments.append(cluster)
        groups[cluster].append(point)

    next_centers = []
    for center, group in zip(centers, groups):
        if group:
            next_centers.append((sum(x for x, _ in group) / len(group), sum(y for _, y in group) / len(group)))
        else:
            next_centers.append(center)

    return {
        "centers": [{"x": x, "y": y} for x, y in next_centers],
        "assignments": assignments,
        "inertia": sum(squared_distance(point, next_centers[cluster]) for point, cluster in zip(points, assignments)),
        "converged": all(squared_distance(old, new) <= 1e-18 for old, new in zip(centers, next_centers)),
    }
