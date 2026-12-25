def gini(a_count, b_count):
    total = a_count + b_count
    return 2 * a_count * b_count / (total * total)


def counts(samples):
    b_count = sum(label for _, label in samples)
    return len(samples) - b_count, b_count


def best_cut(samples):
    a_count, b_count = counts(samples)
    if not a_count or not b_count:
        return None

    total = len(samples)
    before = gini(a_count, b_count)
    best = None
    for axis, coordinate in enumerate(('x', 'y')):
        ordered = sorted(samples, key=lambda sample: sample[0][axis])
        left_b = 0
        for size in range(1, total):
            point, label = ordered[size - 1]
            left_b += label
            lower = point[axis]
            upper = ordered[size][0][axis]
            if lower == upper:
                continue
            left_a = size - left_b
            after = (size * gini(left_a, left_b)
                     + (total - size) * gini(a_count - left_a, b_count - left_b)) / total
            gain = total * (before - after)
            if best is None or gain > best['gain'] + 1e-12:
                threshold = (lower + upper) / 2
                best = dict(axis=coordinate, threshold=threshold if threshold < upper else lower,
                            before=before, after=after, gain=gain)
    return best


def grow_tree(samples, steps):
    leaves = {}
    candidates = {}
    cuts = []

    def add_leaf(identifier, bounds, items):
        a_count, b_count = counts(items)
        leaves[identifier] = (dict(id=identifier, **bounds, aCount=a_count, bCount=b_count,
                                   impurity=gini(a_count, b_count)), items)
        candidate = best_cut(items)
        if candidate is not None:
            candidates[identifier] = candidate

    add_leaf(1, dict(minX=-1, maxX=1, minY=-1, maxY=1), samples)
    while candidates and len(cuts) < steps:
        identifier = max(candidates, key=lambda node: (candidates[node]['gain'], -node))
        cut = candidates.pop(identifier)
        region, items = leaves.pop(identifier)
        threshold = cut['threshold']
        bounds = {key: region[key] for key in ('minX', 'maxX', 'minY', 'maxY')}
        if cut['axis'] == 'x':
            start, end, axis = region['minY'], region['maxY'], 0
            lower, upper = 'minX', 'maxX'
        else:
            start, end, axis = region['minX'], region['maxX'], 1
            lower, upper = 'minY', 'maxY'
        cuts.append(dict(axis=cut['axis'], threshold=threshold, start=start, end=end,
                         before=cut['before'], after=cut['after']))
        left = [item for item in items if item[0][axis] <= threshold]
        right = [item for item in items if item[0][axis] > threshold]
        add_leaf(2 * len(cuts), {**bounds, upper: threshold}, left)
        add_leaf(2 * len(cuts) + 1, {**bounds, lower: threshold}, right)

    regions = [region for region, _ in leaves.values()]
    correct = sum(max(region['aCount'], region['bCount']) for region in regions)
    return dict(regions=regions, cuts=cuts, finished=not candidates, accuracy=correct / len(samples))
