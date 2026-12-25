FROM python:3.12-slim
WORKDIR /app
ENV PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1

COPY requirements.txt ./
RUN pip install --no-cache-dir -r requirements.txt 'gunicorn==27.0.1' \
    && groupadd --system app && useradd --system --create-home --gid app app
COPY app.py ./
COPY algorithms ./algorithms

USER app
CMD ["gunicorn", "--bind", "0.0.0.0:5001", "--access-logfile", "-", "app:app"]
