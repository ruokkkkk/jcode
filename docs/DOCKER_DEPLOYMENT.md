# jcode Docker Deployment Guide

This guide explains how to containerize and deploy jcode using Docker and Docker Compose, enabling consistent, isolated, and reproducible environments across development and production.

## Table of Contents

- [Overview](#overview)
- [Prerequisites](#prerequisites)
- [Quick Start](#quick-start)
- [Dockerfile](#dockerfile)
- [Docker Compose](#docker-compose)
- [Building the Image](#building-the-image)
- [Running the Container](#running-the-container)
- [Configuration](#configuration)
- [Persistent Storage](#persistent-storage)
- [Networking](#networking)
- [Health Checks](#health-checks)
- [Multi-Container Orchestration](#multi-container-orchestration)
- [Kubernetes Deployment](#kubernetes-deployment)
- [CI/CD Integration](#cicd-integration)
- [Monitoring and Logging](#monitoring-and-logging)
- [Security Hardening](#security-hardening)
- [Troubleshooting](#troubleshooting)

---

## Overview

Containerizing jcode provides several benefits:

- **Consistency**: Same environment on every machine — no "works on my machine" issues
- **Isolation**: jcode runs in its own filesystem and process space, independent of the host
- **Reproducibility**: A pinned base image and dependency set guarantee identical builds
- **Portability**: Run on any platform that supports Docker (Windows, macOS, Linux)
- **Orchestration**: Scale and manage with Docker Compose or Kubernetes

### Architecture

```
┌─────────────────────────────────────────────────────┐
│                   Host Machine                       │
│                                                      │
│  ┌─────────────────────────────────────────────────┐ │
│  │            jcode Container                      │ │
│  │                                                  │ │
│  │  ┌──────────┐  ┌────────────┐  ┌────────────┐  │ │
│  │  │ JCodeRepl│  │ AgentScope │  │  JLine3    │  │ │
│  │  │ (main)   │  │  Harness   │  │ Terminal   │  │ │
│  │  └──────────┘  └────────────┘  └────────────┘  │ │
│  │                                                  │ │
│  │  /app/jcode/          ← application code         │ │
│  │  /app/.jcode/         ← workspace (volume)       │ │
│  │  /app/.jcode-history  ← REPL history (volume)    │ │
│  └─────────────────────────────────────────────────┘ │
│                                                      │
│  Port: (interactive TTY required)                    │
│  Volumes: workspace, history                         │
└─────────────────────────────────────────────────────┘
```

> **Note**: jcode is an interactive REPL application that requires a TTY. It is not a long-running web service. The Docker setup here preserves the interactive terminal experience while adding container isolation.

---

## Prerequisites

### Docker Engine

| Platform | Minimum Version | Installation |
|----------|----------------|--------------|
| Windows | Docker Desktop 24.0+ | [docker.com/products/docker-desktop](https://www.docker.com/products/docker-desktop/) |
| macOS | Docker Desktop 24.0+ | [docker.com/products/docker-desktop](https://www.docker.com/products/docker-desktop/) |
| Linux | Docker Engine 24.0+ | [docs.docker.com/engine/install](https://docs.docker.com/engine/install/) |

Verify installation:

```bash
docker --version
# Expected: Docker version 24.x.x or later

docker compose version
# Expected: Docker Compose version v2.x.x or later
```

### Docker Compose (Standalone)

If you're using Docker Desktop (Windows/macOS), Compose is included. On Linux, you may need to install it separately:

```bash
# Linux — install Docker Compose standalone
COMPOSE_VERSION=$(curl -s https://api.github.com/repos/docker/compose/releases/latest | grep tag_name | cut -d '"' -f 4)
sudo curl -L "https://github.com/docker/compose/releases/download/${COMPOSE_VERSION}/docker-compose-$(uname -s)-$(uname -m)" -o /usr/local/bin/docker-compose
sudo chmod +x /usr/local/bin/docker-compose
```

---

## Quick Start

Get jcode running in Docker in under 2 minutes:

```bash
# 1. Clone the repository
git clone https://github.com/<your-repo>/jcode.git
cd jcode

# 2. Build the Docker image
docker compose build

# 3. Run jcode interactively
docker compose run --rm jcode
```

You'll see the jcode REPL prompt:

```
jcode 0.1.0
Type /help for available commands.

jcode>
```

---

## Dockerfile

Create a `Dockerfile` in the project root:

```dockerfile
# ============================================================
# jcode Dockerfile
# Multi-stage build: compile in stage 1, run in stage 2
# ============================================================

# ---------- Stage 1: Build ----------
FROM eclipse-temurin:21-jdk-jammy AS builder

# Install Maven (pinned version matching the Maven Wrapper)
ARG MAVEN_VERSION=3.9.9
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl tar \
    && curl -fsSL "https://archive.apache.org/dist/maven/maven-3/${MAVEN_VERSION}/binaries/apache-maven-${MAVEN_VERSION}-bin.tar.gz" \
       -o /tmp/maven.tar.gz \
    && tar -xzf /tmp/maven.tar.gz -C /opt \
    && ln -s /opt/apache-maven-${MAVEN_VERSION}/bin/mvn /usr/local/bin/mvn \
    && rm /tmp/maven.tar.gz \
    && apt-get purge -y curl tar \
    && apt-get autoremove -y \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /build

# Copy Maven wrapper and pom for dependency caching
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# Download dependencies (cached layer — only re-downloads when pom.xml changes)
RUN ./mvnw dependency:go-offline -B

# Copy source code and build
COPY src/ src/
RUN ./mvnw package -DskipTests -B \
    && mv target/jcode-*.jar /build/jcode.jar

# ---------- Stage 2: Runtime ----------
FROM eclipse-temurin:21-jre-jammy AS runtime

LABEL maintainer="jcode contributors"
LABEL description="jcode — Java AI coding assistant powered by AgentScope Java Harness"
LABEL version="0.1.0-SNAPSHOT"

# Install Git (required by AgentScope shell command execution)
RUN apt-get update \
    && apt-get install -y --no-install-recommends git \
    && rm -rf /var/lib/apt/lists/*

# Create non-root user for security
RUN groupadd --gid 1000 jcode \
    && useradd --uid 1000 --gid jcode --shell /bin/bash --create-home jcode

WORKDIR /app

# Copy the built JAR from stage 1
COPY --from=builder /build/jcode.jar /app/jcode.jar

# Create workspace and history directories
RUN mkdir -p /app/.jcode/workspace /app/.jcode-history \
    && chown -R jcode:jcode /app

# Switch to non-root user
USER jcode

# Default entrypoint: run the REPL
ENTRYPOINT ["java", "-jar", "/app/jcode.jar"]
```

### Why Multi-Stage?

| Stage | Base Image | Purpose | Size |
|-------|-----------|---------|------|
| Builder | `eclipse-temurin:21-jdk-jammy` | Compile with JDK + Maven | ~600 MB (discarded) |
| Runtime | `eclipse-temurin:21-jre-jammy` | Run with JRE only | ~200 MB (final) |

The final image contains only the JRE and the shaded JAR — no build tools, no source code, no Maven cache. This reduces attack surface and image pull time.

---

## Docker Compose

Create a `docker-compose.yml` in the project root:

```yaml
# ============================================================
# jcode Docker Compose Configuration
# ============================================================
version: "3.9"

services:
  jcode:
    build:
      context: .
      dockerfile: Dockerfile
      args:
        MAVEN_VERSION: "3.9.9"
    image: jcode:0.1.0-SNAPSHOT
    container_name: jcode-repl

    # Interactive TTY is required for the REPL
    stdin_open: true
    tty: true

    # Environment variables for configuration
    environment:
      # Required: OpenAI API key (use .env file or Docker secrets in production)
      - OPENAI_API_KEY=${OPENAI_API_KEY}
      # Optional: custom API endpoint
      - OPENAI_BASE_URL=${OPENAI_BASE_URL:-}
      # Optional: model override
      - JCODE_MODEL=${JCODE_MODEL:-gpt-4o}
      # Workspace path inside the container
      - JCODE_WORKSPACE=/app/.jcode/workspace
      # Optional: fixed session ID for persistence across restarts
      # - JCODE_SESSION=my-project-session

    # Persistent volumes
    volumes:
      # Workspace: agent memory, AGENTS.md, session data
      - jcode-workspace:/app/.jcode/workspace
      # REPL command history
      - jcode-history:/app/.jcode-history
      # (Optional) Mount the host project for live code access
      # - ./src:/app/host-src:ro

    # Resource limits
    deploy:
      resources:
        limits:
          memory: 1G
          cpus: "2.0"
        reservations:
          memory: 256M
          cpus: "0.5"

    # Restart policy
    restart: "no"

volumes:
  jcode-workspace:
    driver: local
    labels:
      - "jcode.description=Agent workspace and memory"
  jcode-history:
    driver: local
    labels:
      - "jcode.description=REPL command history"
```

### Environment File

Create a `.env` file (do NOT commit this to version control):

```bash
# .env — Docker Compose environment variables
# Copy this to .env and fill in your values

# Required: Your OpenAI API key
OPENAI_API_KEY=your-key-here

# Optional: Custom API endpoint (e.g., proxy or local LLM)
# OPENAI_BASE_URL=https://api.longcat.chat/openai

# Optional: Model name (defaults to gpt-4o)
# JCODE_MODEL=gpt-4o
```

Add `.env` to `.gitignore`:

```bash
echo ".env" >> .gitignore
```

---

## Building the Image

### Standard Build

```bash
docker compose build
```

### Build with No Cache (Clean Build)

```bash
docker compose build --no-cache
```

### Build with Custom Arguments

```bash
docker compose build --build-arg MAVEN_VERSION=3.9.9
```

### Build and Tag Manually

```bash
docker build -t jcode:0.1.0-SNAPSHOT .
docker build -t jcode:latest .
```

### Verify the Image

```bash
docker images jcode
```

Expected output:

```
REPOSITORY   TAG              IMAGE ID       SIZE
jcode        0.1.0-SNAPSHOT   abc123def456   210MB
jcode        latest           abc123def456   210MB
```

---

## Running the Container

### Interactive REPL (Primary Use Case)

```bash
# Using Docker Compose (recommended)
docker compose run --rm jcode

# Using Docker directly
docker run -it --rm \
  -e OPENAI_API_KEY="${OPENAI_API_KEY}" \
  -v jcode-workspace:/app/.jcode/workspace \
  -v jcode-history:/app/.jcode-history \
  jcode:0.1.0-SNAPSHOT
```

The `--rm` flag removes the container when you exit, keeping your system clean. Your workspace data persists in the named volumes.

### Run with Host Project Mounted

To let jcode access your host project files:

```bash
docker run -it --rm \
  -e OPENAI_API_KEY="${OPENAI_API_KEY}" \
  -v "$(pwd)":/app/host-project:ro \
  -v jcode-workspace:/app/.jcode/workspace \
  -v jcode-history:/app/.jcode-history \
  jcode:0.1.0-SNAPSHOT
```

### Run with Custom Workspace

```bash
docker run -it --rm \
  -e OPENAI_API_KEY="${OPENAI_API_KEY}" \
  -e JCODE_WORKSPACE=/app/.jcode/workspace \
  -e JCODE_MODEL=gpt-4-turbo \
  -v jcode-workspace:/app/.jcode/workspace \
  -v jcode-history:/app/.jcode-history \
  jcode:0.1.0-SNAPSHOT
```

### Detached Mode (Background)

Since jcode is interactive, detached mode is not the primary use case. However, you can start it in the background and attach later:

```bash
# Start in background
docker compose up -d jcode

# Attach to the running container
docker attach jcode-repl

# Detach without stopping: press Ctrl+P, then Ctrl+Q
```

---

## Configuration

### Environment Variables in Docker

| Variable | Required | Default | Description |
|----------|----------|---------|-------------|
| `OPENAI_API_KEY` | Yes | — | OpenAI API key |
| `OPENAI_BASE_URL` | No | — | Custom API endpoint URL |
| `JCODE_MODEL` | No | `gpt-4o` | Model name |
| `JCODE_WORKSPACE` | No | `/app/.jcode/workspace` | Workspace directory inside container |
| `JCODE_SESSION` | No | auto-generated | Fixed session ID for persistence |

### Using Docker Secrets (Production)

For production deployments, avoid passing the API key as an environment variable. Use Docker secrets:

```yaml
# docker-compose.yml (production variant)
services:
  jcode:
    # ... other config ...
    secrets:
      - openai_api_key

secrets:
  openai_api_key:
    file: ./secrets/openai_api_key.txt
```

Then in your application, read from `/run/secrets/openai_api_key`. (This requires a small wrapper script or Java code change to read the secret file.)

---

## Persistent Storage

### Named Volumes

Docker Compose creates named volumes that persist across container restarts:

```bash
# List volumes
docker volume ls | grep jcode

# Inspect a volume
docker volume inspect jcode_jcode-workspace

# Backup a volume
docker run --rm \
  -v jcode_jcode-workspace:/data \
  -v "$(pwd)":/backup \
  alpine tar czf /backup/jcode-workspace-backup.tar.gz -C /data .

# Restore a volume
docker run --rm \
  -v jcode_jcode-workspace:/data \
  -v "$(pwd)":/backup \
  alpine sh -c "cd /data && tar xzf /backup/jcode-workspace-backup.tar.gz"
```

### Bind Mounts (Development)

For development, bind mounts let you edit host files and see changes immediately:

```yaml
# docker-compose.override.yml (auto-loaded by docker compose)
services:
  jcode:
    volumes:
      - ./src:/app/src:ro           # Read-only source mount
      - ./target:/app/target:ro     # Read-only build output
      - jcode-workspace:/app/.jcode/workspace
      - jcode-history:/app/.jcode-history
```

---

## Networking

jcode itself does not expose network ports — it is an interactive terminal application. However, if you need the container to reach external services:

### Default Networking

By default, Docker Compose creates a bridge network. The container can reach the internet for API calls.

### Custom Network

```yaml
services:
  jcode:
    # ... other config ...
    networks:
      - jcode-net

networks:
  jcode-net:
    driver: bridge
```

### Accessing Host Services

```bash
# Linux — use host.docker.internal
docker run -it --rm \
  -e OPENAI_API_KEY="${OPENAI_API_KEY}" \
  -e OPENAI_BASE_URL=http://host.docker.internal:8080 \
  jcode:0.1.0-SNAPSHOT
```

---

## Health Checks

Since jcode is an interactive REPL (not a daemon), traditional health checks don't apply directly. If you're running jcode as part of an automated pipeline, you can verify the JAR is functional:

```dockerfile
# Add to Dockerfile (runtime stage)
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD java -cp /app/jcode.jar jcode.JCodeRepl --version || exit 1
```

> This requires adding a `--version` flag to `JCodeRepl.main()`. For now, the simplest check is:

```bash
# Verify the JAR is valid
docker run --rm jcode:0.1.0-SNAPSHOT java -jar /app/jcode.jar 2>&1 | head -5
```

---

## Multi-Container Orchestration

### Development Stack with Docker Compose Override

Create `docker-compose.override.yml` for local development:

```yaml
# docker-compose.override.yml
# Automatically merged with docker-compose.yml when running docker compose up
version: "3.9"

services:
  jcode:
    # Mount source for live editing
    volumes:
      - ./src:/app/src:ro
      - jcode-workspace:/app/.jcode/workspace
      - jcode-history:/app/.jcode-history
    # Override entrypoint for debugging
    # entrypoint: ["sleep", "infinity"]
```

### Multiple jcode Instances

Run separate jcode instances for different projects:

```yaml
# docker-compose.multi.yml
version: "3.9"

services:
  jcode-project-a:
    build: .
    image: jcode:0.1.0-SNAPSHOT
    container_name: jcode-project-a
    stdin_open: true
    tty: true
    environment:
      - OPENAI_API_KEY=${OPENAI_API_KEY}
      - JCODE_WORKSPACE=/app/.jcode/workspace-a
      - JCODE_SESSION=project-a
    volumes:
      - ./project-a:/app/host-project:ro
      - jcode-workspace-a:/app/.jcode/workspace-a
      - jcode-history-a:/app/.jcode-history

  jcode-project-b:
    build: .
    image: jcode:0.1.0-SNAPSHOT
    container_name: jcode-project-b
    stdin_open: true
    tty: true
    environment:
      - OPENAI_API_KEY=${OPENAI_API_KEY}
      - JCODE_WORKSPACE=/app/.jcode/workspace-b
      - JCODE_SESSION=project-b
    volumes:
      - ./project-b:/app/host-project:ro
      - jcode-workspace-b:/app/.jcode/workspace-b
      - jcode-history-b:/app/.jcode-history

volumes:
  jcode-workspace-a:
  jcode-workspace-b:
  jcode-history-a:
  jcode-history-b:
```

Run with:

```bash
docker compose -f docker-compose.yml -f docker-compose.multi.yml run --rm jcode-project-a
```

---

## Kubernetes Deployment

While jcode is primarily an interactive tool, you can run it in Kubernetes for persistent, resumable sessions.

### Deployment Manifest

```yaml
# k8s-deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: jcode
  labels:
    app: jcode
spec:
  replicas: 1
  selector:
    matchLabels:
      app: jcode
  template:
    metadata:
      labels:
        app: jcode
    spec:
      containers:
        - name: jcode
          image: jcode:0.1.0-SNAPSHOT
          imagePullPolicy: IfNotPresent
          stdin: true
          tty: true
          env:
            - name: OPENAI_API_KEY
              valueFrom:
                secretKeyRef:
                  name: jcode-secrets
                  key: openai-api-key
            - name: JCODE_WORKSPACE
              value: /app/.jcode/workspace
          volumeMounts:
            - name: workspace
              mountPath: /app/.jcode/workspace
            - name: history
              mountPath: /app/.jcode-history
          resources:
            requests:
              memory: "256Mi"
              cpu: "250m"
            limits:
              memory: "1Gi"
              cpu: "2000m"
      volumes:
        - name: workspace
          persistentVolumeClaim:
            claimName: jcode-workspace-pvc
        - name: history
          emptyDir: {}
---
apiVersion: v1
kind: PersistentVolumeClaim
metadata:
  name: jcode-workspace-pvc
spec:
  accessModes:
    - ReadWriteOnce
  resources:
    requests:
      storage: 1Gi
---
apiVersion: v1
kind: Secret
metadata:
  name: jcode-secrets
type: Opaque
stringData:
  openai-api-key: "your-key-here"
```

### Deploy

```bash
kubectl apply -f k8s-deployment.yaml

# Attach to the running pod
kubectl attach -it deployment/jcode
```

---

## CI/CD Integration

### GitHub Actions

```yaml
# .github/workflows/docker-build.yml
name: Build and Push jcode Docker Image

on:
  push:
    branches: [main]
    tags: ["v*"]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: Set up Docker Buildx
        uses: docker/setup-buildx-action@v3

      - name: Log in to Container Registry
        uses: docker/login-action@v3
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}

      - name: Build and push
        uses: docker/build-push-action@v5
        with:
          context: .
          push: true
          tags: |
            ghcr.io/${{ github.repository }}:latest
            ghcr.io/${{ github.repository }}:${{ github.sha }}
          cache-from: type=gha
          cache-to: type=gha,mode=max
```

### GitLab CI

```yaml
# .gitlab-ci.yml
docker-build:
  stage: build
  image: docker:24
  services:
    - docker:24-dind
  script:
    - docker build -t $CI_REGISTRY_IMAGE:$CI_COMMIT_SHA .
    - docker login -u $CI_REGISTRY_USER -p $CI_REGISTRY_PASSWORD $CI_REGISTRY
    - docker push $CI_REGISTRY_IMAGE:$CI_COMMIT_SHA
  only:
    - main
```

---

## Monitoring and Logging

### View Logs

```bash
# Docker Compose
docker compose logs -f jcode

# Docker directly
docker logs -f jcode-repl
```

### Log to File

```yaml
# docker-compose.yml — add logging config
services:
  jcode:
    # ... other config ...
    logging:
      driver: json-file
      options:
        max-size: "10m"
        max-file: "3"
```

### Structured Logging with Fluentd

```yaml
services:
  jcode:
    logging:
      driver: fluentd
      options:
        fluentd-address: localhost:24224
        tag: jcode.repl
```

---

## Security Hardening

### 1. Non-Root User

The Dockerfile creates a `jcode` user (UID 1000) and switches to it. Never run as root:

```dockerfile
USER jcode
```

### 2. Read-Only Root Filesystem

```yaml
# docker-compose.yml
services:
  jcode:
    read_only: true
    tmpfs:
      - /tmp
    volumes:
      - jcode-workspace:/app/.jcode/workspace
      - jcode-history:/app/.jcode-history
```

### 3. No New Privileges

```yaml
services:
  jcode:
    security_opt:
      - no-new-privileges:true
```

### 4. Drop Capabilities

```yaml
services:
  jcode:
    cap_drop:
      - ALL
```

### 5. Image Scanning

```bash
# Scan for vulnerabilities
docker scout cves jcode:0.1.0-SNAPSHOT

# Or use Trivy
trivy image jcode:0.1.0-SNAPSHOT
```

### 6. Pin Base Image Digest

```dockerfile
# Instead of:
FROM eclipse-temurin:21-jre-jammy

# Use a pinned digest:
FROM eclipse-temurin:21-jre-jammy@sha256:abc123...
```

Get the digest:

```bash
docker image inspect eclipse-temurin:21-jre-jammy --format='{{index .RepoDigests 0}}'
```

---

## Troubleshooting

### Container Exits Immediately

**Symptom**: `docker run` exits without showing the REPL prompt.

**Cause**: No TTY allocated or missing API key.

**Fix**:

```bash
# Ensure interactive TTY flags are set
docker run -it --rm -e OPENAI_API_KEY="${OPENAI_API_KEY}" jcode:0.1.0-SNAPSHOT
```

### "OpenAI API key not found"

**Symptom**: Error message about missing API key.

**Fix**:

```bash
# Verify the key is set in your environment
echo $OPENAI_API_KEY

# Or pass it explicitly
docker run -it --rm -e OPENAI_API_KEY="sk-..." jcode:0.1.0-SNAPSHOT
```

### "Failed to initialize terminal" in Container

**Symptom**: JLine3 cannot create a terminal inside the container.

**Fix**: Ensure `stdin_open: true` and `tty: true` are set in `docker-compose.yml`, or use `-it` flags with `docker run`.

### Workspace Not Persisting

**Symptom**: Agent memory and session data are lost between container restarts.

**Fix**: Verify volumes are mounted correctly:

```bash
# Check volume mounts
docker inspect jcode-repl --format='{{json .Mounts}}'

# List volumes
docker volume ls
```

### Build Fails at Dependency Download

**Symptom**: `mvnw package` fails with network errors.

**Fix**:

```bash
# Check proxy settings
docker build --network=host -t jcode:0.1.0-SNAPSHOT .

# Or configure Maven proxy in the Dockerfile
RUN mkdir -p /root/.m2 && \
    echo '<settings><proxies>...</proxies></settings>' > /root/.m2/settings.xml
```

### Out of Memory

**Symptom**: Container is killed by Docker or the OS.

