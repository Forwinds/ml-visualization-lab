from flask import Flask, request

from algorithms.decision_tree import grow_tree
from algorithms.dbscan import scan_density
from algorithms.pca import project_pca
from algorithms.svm import train_svm
from algorithms.k_means import cluster_step
from algorithms.knn import classify
from algorithms.label_propagation import propagate
from algorithms.linear_regression import gradient_step
from algorithms.logistic_regression import train_logistic


app = Flask(__name__)


@app.get("/healthz")
def health():
    return {"status": "ok"}


def in_range(value, limit):
    return type(value) in (int, float) and -limit <= value <= limit


def read_point(value):
    if not isinstance(value, dict) or not in_range(value.get("x"), 1) or not in_range(value.get("y"), 1):
        return None
    return (value["x"], value["y"])


def read_points(samples, limit, minimum=2):
    if not isinstance(samples, list) or not minimum <= len(samples) <= limit:
        return None
    points = []
    for sample in samples:
        point = read_point(sample)
        if point is None:
            return None
        points.append(point)
    return points


def read_binary_samples(raw_samples):
    if not isinstance(raw_samples, list) or not 2 <= len(raw_samples) <= 100:
        return None
    samples = []
    for sample in raw_samples:
        if not isinstance(sample, dict):
            return None
        point, label = read_point(sample.get("point")), sample.get("label")
        if point is None or type(label) is not int or label not in (0, 1):
            return None
        samples.append((point, label))
    if {label for _, label in samples} != {0, 1}:
        return None
    return samples


@app.post('/<any(svm,dbscan,pca):algorithm>/step')
def step_visual_experiment(algorithm):
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return {'error': 'Expected a JSON object'}, 400
    step = payload.get('step')
    if type(step) is not int or step < 1:
        return {'error': 'Provide a positive step'}, 400
    raw_samples = payload.get('samples')
    if algorithm == 'svm':
        samples = read_binary_samples(raw_samples)
        penalty = payload.get('penalty')
        if samples is None or step > 200 or not in_range(penalty, 10) or penalty < 0.1:
            return {'error': 'Invalid SVM configuration'}, 400
        return train_svm(samples, step, penalty)
    points = read_points([item.get('point') if isinstance(item, dict) else None for item in raw_samples], 100) if isinstance(raw_samples, list) else None
    if points is None:
        return {'error': 'Provide 2 to 100 valid points'}, 400
    if algorithm == 'dbscan':
        epsilon, minimum = payload.get('epsilon'), payload.get('minPoints')
        if step > len(points) or not in_range(epsilon, 2) or epsilon < 0.01 or type(minimum) is not int or not 2 <= minimum <= len(points):
            return {'error': 'Invalid DBSCAN configuration'}, 400
        return scan_density(points, step, epsilon, minimum)
    if step > 3:
        return {'error': 'PCA has three stages'}, 400
    return project_pca(points, step)


@app.post("/decision-tree/step")
def step_decision_tree():
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return {"error": "Expected a JSON object"}, 400
    samples = read_binary_samples(payload.get("samples"))
    step = payload.get("step")
    if samples is None:
        return {"error": "Provide 2 to 100 valid points, with at least one point from each class"}, 400
    if type(step) is not int or not 1 <= step < len(samples):
        return {"error": "The step must be positive and smaller than the sample count"}, 400

    return grow_tree(samples, step)


@app.post("/logistic-regression/step")
def step_logistic_regression():
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return {"error": "Expected a JSON object"}, 400
    samples = read_binary_samples(payload.get("samples"))
    step = payload.get("step")
    if samples is None or type(step) is not int or not 1 <= step <= 1000:
        return {"error": "Provide points from both classes and a step between 1 and 1000"}, 400
    return train_logistic(samples, step)


@app.post("/linear-regression/step")
def step_linear_regression():
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return {"error": "Expected a JSON object"}, 400

    points = read_points(payload.get("points"), 100)
    if points is None:
        return {"error": "Provide 2 to 100 points with x and y between -1 and 1"}, 400

    line = payload.get("line")
    if not isinstance(line, dict) or not all(in_range(line.get(key), 1_000_000) for key in ("slope", "intercept")):
        return {"error": "Provide finite slope and intercept within ±1000000"}, 400

    learning_rate = payload.get("learningRate", 0.2)

    if not in_range(learning_rate, 0.5) or learning_rate < 0.01:
        return {"error": "Learning rate must be between 0.01 and 0.5"}, 400
    return gradient_step(points, line["slope"], line["intercept"], learning_rate)


@app.post("/k-means/step")
def step_k_means():
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return {"error": "Expected a JSON object"}, 400

    points = read_points(payload.get("points"), 100)
    centers = read_points(payload.get("centers"), 6)
    if points is None or centers is None or len(centers) > len(points):
        return {"error": "Provide 2 to 100 samples and 2 to 6 centers, with at least as many samples as centers"}, 400

    return cluster_step(points, centers)


@app.post("/knn/step")
def step_knn():
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return {"error": "Expected a JSON object"}, 400

    raw_samples = payload.get("samples")
    raw_query = payload.get("query")
    raw_queries = payload.get("queries")
    class_count = payload.get("classCount", 3)
    k = payload.get("k")
    if not isinstance(raw_samples, list) or not 2 <= len(raw_samples) <= 100:
        return {"error": "Provide 2 to 100 labeled samples"}, 400
    if type(class_count) is not int or not 2 <= class_count <= 6:
        return {"error": "Provide a class count between 2 and 6"}, 400
    if raw_queries is None:
        query = read_point(raw_query)
        if query is None:
            return {"error": "Provide a query point"}, 400
    else:
        queries = read_points(raw_queries, 30, minimum=1)
        if raw_query is not None or queries is None:
            return {"error": "Provide 1 to 30 query points"}, 400
    if type(k) is not int or not 1 <= k <= min(9, len(raw_samples)):
        return {"error": "K must be between 1 and 9 and must not exceed the sample count"}, 400

    samples = []
    for sample in raw_samples:
        if not isinstance(sample, dict):
            return {"error": "Each sample must contain a point and a class label"}, 400
        point = read_point(sample.get("point"))
        label = sample.get("label")
        if point is None or type(label) is not int or not 0 <= label < class_count:
            return {"error": "Each sample needs valid coordinates and a label within the class count"}, 400
        samples.append((point, label))

    if len({label for _, label in samples}) < 2:
        return {"error": "Provide samples from at least two classes"}, 400

    if raw_queries is None:
        return classify(samples, query, k, class_count)
    return {"predictions": [classify(samples, query, k, class_count) for query in queries]}


@app.post("/label-propagation/step")
def step_label_propagation():
    payload = request.get_json(silent=True)
    if not isinstance(payload, dict):
        return {"error": "Expected a JSON object"}, 400

    samples = payload.get("points")
    class_count = payload.get("classCount", 2)
    k = payload.get("k")
    if type(class_count) is not int or not 2 <= class_count <= 6:
        return {"error": "Provide a class count between 2 and 6"}, 400
    if not isinstance(samples, list) or not 3 <= len(samples) <= 100:
        return {"error": "Provide 3 to 100 points"}, 400
    if type(k) is not int or not 1 <= k <= min(9, len(samples) - 1):
        return {"error": "K must be between 1 and 9 and be smaller than the point count"}, 400

    points, labels = [], []
    for sample in samples:
        if not isinstance(sample, dict):
            return {"error": "Each sample needs a point"}, 400
        point = read_point(sample.get("point"))
        label = sample.get("label")
        if point is None or (label is not None and (type(label) is not int or not 0 <= label < class_count)):
            return {"error": "Each sample needs valid coordinates and an optional label within the class count"}, 400
        points.append(point)
        labels.append(label)
    if set(labels) != {None, *range(class_count)}:
        return {"error": "Provide at least one point per class and at least one unlabeled point"}, 400

    scores = None
    if payload.get("scores") is not None:
        previous = payload["scores"]
        if not isinstance(previous, list) or len(previous) != len(points):
            return {"error": "Provide one score per point"}, 400
        scores = []
        for score in previous:
            values = score.get("values") if isinstance(score, dict) else None
            if (not isinstance(values, list) or len(values) != class_count
                    or not all(in_range(value, 1) and value >= 0 for value in values)):
                return {"error": "Provide one score between 0 and 1 per class"}, 400
            scores.append(values)

    return propagate(points, labels, k, class_count, scores)
