# Simulation Engine image: the FastAPI HTTP API in front of the Mesa model.
# Build context: the simulationEngine/ folder. The road-network map is not baked in: it is mounted at
# /app/maps, like the S3 maps bucket in the deployed system.

FROM python:3.12-slim
ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1
WORKDIR /app

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY . .
RUN useradd --system --no-create-home engine
USER engine

EXPOSE 8000
HEALTHCHECK --interval=10s --timeout=3s --start-period=20s --retries=3 \
    CMD ["python", "-c", "import urllib.request; urllib.request.urlopen('http://localhost:8000/health', timeout=2)"]
CMD ["uvicorn", "api.server:app", "--host", "0.0.0.0", "--port", "8000"]
