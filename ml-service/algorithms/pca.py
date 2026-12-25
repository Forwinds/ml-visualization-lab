from math import atan2, cos, hypot, sin


def project_pca(points, step):
    count = len(points)
    mean_x = sum(x for x, _ in points) / count
    mean_y = sum(y for _, y in points) / count
    centered = [(x - mean_x, y - mean_y) for x, y in points]
    xx = sum(x * x for x, _ in centered) / (count - 1)
    xy = sum(x * y for x, y in centered) / (count - 1)
    yy = sum(y * y for _, y in centered) / (count - 1)
    gap = hypot(xx - yy, 2 * xy)
    direction = atan2(2 * xy, xx - yy) / 2 if gap > 1e-14 else 0
    axis_x, axis_y = cos(direction), sin(direction)
    eigenvalue = (xx + yy + gap) / 2
    ratio = min(1, eigenvalue / (xx + yy)) if xx + yy > 0 else 0
    coordinates = [x * axis_x + y * axis_y for x, y in centered]
    return dict(mean=dict(x=mean_x, y=mean_y), axis=dict(x=axis_x, y=axis_y),
                covariance=dict(xx=xx, xy=xy, yy=yy), degenerate=gap <= 1e-14,
                coordinates=coordinates, metric=ratio, step=step, finished=step == 3)
