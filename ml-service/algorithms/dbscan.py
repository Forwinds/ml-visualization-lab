from collections import deque

from algorithms.geometry import squared_distance


def scan_density(points, steps, epsilon, min_points):
    neighbors = [[j for j, other in enumerate(points) if squared_distance(point, other) <= epsilon ** 2 + 1e-12]
                 for point in points]
    clusters = [None] * len(points)
    kinds = ['unvisited'] * len(points)
    unvisited = set(range(len(points)))
    frontier = deque()
    queued = set()
    cluster_count = 0
    current = None
    for _ in range(steps):
        if frontier:
            current = frontier.popleft()
            queued.remove(current)
            clusters[current] = cluster_count
        else:
            current = min(unvisited)
        unvisited.remove(current)
        adjacent = neighbors[current]
        if len(adjacent) >= min_points:
            if clusters[current] is None:
                cluster_count += 1
                clusters[current] = cluster_count
            kinds[current] = 'core'
            for index in adjacent:
                if kinds[index] == 'noise':
                    kinds[index] = 'border'
                    clusters[index] = cluster_count
                elif index in unvisited and index not in queued:
                    frontier.append(index)
                    queued.add(index)
        else:
            kinds[current] = 'border' if clusters[current] is not None else 'noise'

    return dict(neighbors=neighbors, clusters=clusters, kinds=kinds, current=current, frontier=list(frontier),
                metric=cluster_count, step=steps, finished=not unvisited)
