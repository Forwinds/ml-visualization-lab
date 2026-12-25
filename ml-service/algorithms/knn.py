from algorithms.geometry import squared_distance


def classify(samples, query, k, class_count=3):
    neighbors = sorted(range(len(samples)), key=lambda index: squared_distance(samples[index][0], query))[:k]
    labels = [samples[index][1] for index in neighbors]
    votes = [labels.count(label) for label in range(class_count)]
    # Among tied classes, take the class of the closest neighbor with the highest vote count.
    prediction = next(label for label in labels if votes[label] == max(votes))
    return {"neighbors": neighbors, "votes": votes, "prediction": prediction}
