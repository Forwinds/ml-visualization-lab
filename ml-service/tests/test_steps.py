import unittest

from app import app


LEFT = {"x": -1, "y": -1}
RIGHT = {"x": 1, "y": 1}
SAMPLES = [{"point": LEFT, "label": 0}, {"point": RIGHT, "label": 1}]


class StepTests(unittest.TestCase):
    def setUp(self):
        self.client = app.test_client()

    def step(self, algorithm, **payload):
        response = self.client.post(f"/{algorithm}/step", json=payload)
        self.assertEqual(response.status_code, 200, response.get_json())
        return response.get_json()

    def test_linear_regression_reduces_error(self):
        result = self.step("linear-regression", points=[LEFT, RIGHT], line={"slope": 0, "intercept": 0})
        self.assertLess(result["mse"], result["previousMse"])

    def test_linear_regression_custom_learning_rate(self):
        result = self.step(
            "linear-regression",
            points=[{"x": -0.5, "y": -0.5}, {"x": 0.5, "y": 0.5}],
            line={"slope": 0, "intercept": 0},
            learningRate=0.35,
        )
        self.assertAlmostEqual(result["line"]["slope"], 0.175)
        self.assertAlmostEqual(result["line"]["intercept"], 0)
        self.assertAlmostEqual(result["mse"], 0.17015625)

    def test_learning_rate_bounds_and_default(self):
        # Asymmetric points exercise both the slope and intercept updates.
        for options, expected in [({}, 0.2), ({"learningRate": 0.01}, 0.01), ({"learningRate": 0.5}, 0.5)]:
            with self.subTest(options=options):
                result = self.step(
                    "linear-regression", points=[{"x": 0, "y": 0}, RIGHT],
                    line={"slope": 0, "intercept": 0}, **options,
                )
                self.assertAlmostEqual(result["line"]["slope"], expected)
                self.assertAlmostEqual(result["line"]["intercept"], expected)

    def test_invalid_learning_rates_are_rejected(self):
        for rate in (0, 0.009, 0.501, -0.1, None, True, "0.35"):
            with self.subTest(rate=rate):
                response = self.client.post("/linear-regression/step", json={
                    "points": [LEFT, RIGHT], "line": {"slope": 0, "intercept": 0},
                    "learningRate": rate,
                })
                self.assertEqual(response.status_code, 400)

    def test_logistic_regression_reduces_loss(self):
        result = self.step("logistic-regression", samples=SAMPLES, step=1)
        self.assertLess(result["loss"], result["previousLoss"])

    def test_svm_separates_opposite_samples(self):
        result = self.step("svm", samples=SAMPLES, step=1, penalty=1)
        self.assertTrue(all(margin > 0 for margin in result["margins"]))

    def test_tree_splits_pure_regions(self):
        result = self.step("decision-tree", samples=SAMPLES, step=1)
        self.assertEqual(result["accuracy"], 1)
        self.assertTrue(result["finished"])

    def test_knn_returns_predictions_in_query_order(self):
        result = self.step("knn", samples=SAMPLES, queries=[RIGHT, LEFT], k=1, classCount=2)
        self.assertEqual([p["prediction"] for p in result["predictions"]], [1, 0])

    def test_k_means_fixed_centers(self):
        result = self.step("k-means", points=[LEFT, RIGHT], centers=[LEFT, RIGHT])
        self.assertTrue(result["converged"])
        self.assertEqual(result["inertia"], 0)

    def test_dbscan_noise_can_become_border(self):
        samples = [{"point": {"x": x, "y": 0}} for x in (0, 0.1, 0.2)]
        params = dict(samples=samples, minPoints=3, epsilon=0.11)
        self.assertEqual(self.step("dbscan", step=1, **params)["kinds"][0], "noise")
        self.assertEqual(self.step("dbscan", step=2, **params)["kinds"][0], "border")

    def test_pca_collinear_points(self):
        result = self.step("pca", samples=SAMPLES, step=3)
        self.assertAlmostEqual(result["metric"], 1)
        self.assertAlmostEqual(sum(result["coordinates"]), 0)

    def test_propagation_keeps_seeds_fixed(self):
        points = SAMPLES + [{"point": {"x": -0.9, "y": -1}, "label": None}]
        result = self.step("label-propagation", points=points, classCount=2, k=1)
        self.assertEqual([s["values"] for s in result["scores"]], [[1, 0], [0, 1], [1, 0]])

    def test_invalid_parameters_are_rejected(self):
        for algorithm, payload in [
            ("knn", dict(samples=SAMPLES, queries=[LEFT], k=3)),
            ("pca", dict(samples=SAMPLES, step=4)),
            ("svm", dict(samples=SAMPLES, step=True, penalty=1)),
            ("label-propagation", dict(points=SAMPLES, classCount=2, k=1)),
        ]:
            with self.subTest(algorithm=algorithm):
                response = self.client.post(f"/{algorithm}/step", json=payload)
                self.assertEqual(response.status_code, 400)
