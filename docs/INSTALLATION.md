# jcode Installation Guide

This guide walks you through setting up jcode — a Java-based AI coding assistant powered by AgentScope Java Harness — on your local machine.

## Table of Contents

- [System Requirements](#system-requirements)
- [Prerequisites](#prerequisites)
- [Installation Steps](#installation-steps)
- [API Key Configuration](#api-key-configuration)
- [Building the Project](#building-the-project)
- [IDE Setup](#ide-setup)
- [Verifying the Installation](#verifying-the-installation)
- [Uninstallation](#uninstallation)
- [Next Steps](#next-steps)

---

## System Requirements

### Minimum Hardware

| Component | Requirement |
|-----------|-------------|
| CPU | x86_64 or ARM64 processor |
| RAM | 4 GB (8 GB recommended) |
| Disk | 500 MB free space (for JDK, Maven dependencies, and build artifacts) |
| Network | Internet connection required for API calls and dependency downloads |

### Supported Operating Systems

| OS | Version | Notes |
|----|---------|-------|
| Windows | 10, 11, Server 2019+ | Use `mvnw.cmd` and `jcode.bat` |
| macOS | 12 (Monterey)+ | Apple Silicon and Intel supported |
| Linux | Ubuntu 20.04+, Fedora 35+, Debian 11+ | Any distro with glibc 2.31+ |

### Required Software

| Software | Minimum Version | Purpose |
|----------|----------------|---------|
| JDK | 21 | Compilation and runtime |
| Git | 2.30+ | Cloning the repository (optional) |

> **Maven is NOT required.** jcode ships with the Maven Wrapper (`mvnw` / `mvnw.cmd`), which automatically downloads and uses the correct Maven version (3.9.9).

---

## Prerequisites

### 1. Install JDK 21+

jcode requires Java 21 or later. Choose one of the following distributions:

#### Option A: Oracle JDK 21

Download from [oracle.com/java](https://www.oracle.com/java/technologies/downloads/#java21) and run the installer.

#### Option B: Eclipse Temurin (Recommended)

Download from [adoptium.net](https://adoptium.net/temurin/releases/?version=21) — free, open-source, and well-tested.

#### Option C: SDKMAN! (macOS / Linux)

```bash
sdk install java 21.0.4-tem
```

#### Verify JDK Installation

```bash
java -version
```

Expected output (version number may vary):

```
openjdk version "21.0.4" 2024-07-16
OpenJDK Runtime Environment Temurin-21.0.4+7 (build 21.0.4+7-LTS)
OpenJDK 64-Bit Server VM Temurin-21.0.4+7 (build 21.0.4+7-LTS, mixed mode, sharing)
```

Ensure `JAVA_HOME` is set:

```bash
# macOS / Linux
echo $JAVA_HOME

# Windows (PowerShell)
echo $env:JAVA_HOME
```

If not set, configure it:

```bash
# macOS / Linux — add to ~/.bashrc or ~/.zshrc
export JAVA_HOME=$(dirname $(dirname $(readlink -f $(which java))))

# Windows — System Environment Variables
# Set JAVA_HOME to the JDK installation directory, e.g., C:\Program Files\Java\jdk-21
```

### 2. Install Git (Optional)

Git is needed if you plan to clone the repository or contribute changes.

- **Windows**: Download from [git-scm.com](https://git-scm.com/download/win)
- **macOS**: `brew install git` or install Xcode Command Line Tools
- **Linux**: `sudo apt install git` (Debian/Ubuntu) or `sudo dnf install git` (Fedora)

---

## Installation Steps

### Step 1: Obtain the Project

#### Option A: Clone with Git

```bash
git clone https://github.com/<your-repo>/jcode.git
cd jcode
```

#### Option B: Download and Extract

Download the project archive and extract it to your preferred directory:

```bash
# Example: extract to ~/projects/jcode
mkdir -p ~/projects
cd ~/projects
unzip jcode.zip   # or tar -xzf jcode.tar.gz
cd jcode
```

### Step 2: Verify the Project Structure

After obtaining the project, confirm the following structure exists:

```
jcode/
├── mvnw              # Maven Wrapper script (macOS / Linux)
├── mvnw.cmd          # Maven Wrapper script (Windows)
├── .mvn/wrapper/     # Maven Wrapper configuration
├── pom.xml           # Maven build configuration
├── jcode.bat         # Windows launcher script
├── src/
│   ├── main/
│   │   ├── java/jcode/    # Application source code
│   │   └── resources/     # Configuration files
│   └── test/              # Test source code
└── target/                # Build output (created after first build)
```

### Step 3: Make the Maven Wrapper Executable (macOS / Linux Only)

```bash
chmod +x mvnw
```

> **Windows users**: This step is not needed. Use `mvnw.cmd` directly.

---

## API Key Configuration

jcode requires an API key to communicate with an OpenAI-compatible language model endpoint. You can configure this in two ways.

### Option A: Environment Variable (Recommended)

This is the most portable approach — the key is not stored in any file.

#### Windows (PowerShell)

```powershell
$env:OPENAI_API_KEY = "your-key-here"
```

To make it permanent, add it to your user environment variables:

```powershell
[System.Environment]::SetEnvironmentVariable("OPENAI_API_KEY", "your-key-here", "User")
```

#### macOS / Linux

Add to your shell profile (`~/.bashrc`, `~/.zshrc`, or `~/.profile`):

```bash
export OPENAI_API_KEY="your-key-here"
```

Then reload:

```bash
source ~/.bashrc   # or source ~/.zshrc
```

### Option B: application.properties File

Copy the template and fill in your key:

```bash
# The file already exists at src/main/resources/application.properties
# Edit it with your preferred editor
```

Set the following properties:

```properties
# Required: Your API key
openai.api.key=your-key-here

# Optional: Custom API endpoint (defaults to api.openai.com)
openai.base.url=https://api.openai.com/v1

# Optional: Model name (defaults to gpt-4o)
openai.model=gpt-4o
```

> **Security Note**: If you use `application.properties`, ensure the file is listed in `.gitignore` before committing to a shared repository to avoid accidentally exposing your API key.

### Configuration Priority

When multiple configuration sources are present, jcode resolves them in this order (highest priority first):

1. **Environment variables** (`OPENAI_API_KEY`, `OPENAI_BASE_URL`, `JCODE_MODEL`, `JCODE_WORKSPACE`, `JCODE_SESSION`)
2. **`application.properties`** file on the classpath
3. **Built-in defaults** (e.g., model defaults to `gpt-4o`, workspace defaults to `.jcode/workspace`)

---

## Building the Project

### Build and Package

This command compiles the source code, resolves all dependencies, and produces an executable JAR with all dependencies bundled (via the Maven Shade plugin).

#### Windows

```powershell
.\mvnw.cmd package -DskipTests
```

#### macOS / Linux

```bash
./mvnw package -DskipTests
```

On the first run, the Maven Wrapper will download Maven 3.9.9 and all project dependencies. This may take a few minutes depending on your network speed.

### Build Output

After a successful build, the shaded JAR is located at:

```
target/jcode-0.1.0-SNAPSHOT.jar
```

### Run Without Packaging (Development)

For faster iteration during development, you can run directly through the Maven exec plugin without creating a JAR:

#### Windows

```powershell
.\mvnw.cmd exec:java
```

#### macOS / Linux

```bash
./mvnw exec:java
```

### Run the Packaged JAR

```bash
java -jar target/jcode-0.1.0-SNAPSHOT.jar
```

### Using the Windows Launcher

On Windows, you can use the provided `jcode.bat` script, which:

1. Validates that an API key is configured (either via environment variable or `application.properties`)
2. Locates `sh.exe` from your Git installation (required for AgentScope shell command execution)
3. Launches jcode via the Maven Wrapper

```powershell
.\jcode.bat
```

---

## IDE Setup

### IntelliJ IDEA (Recommended)

1. **Open the project**: File → Open → select the `jcode/` directory (or `pom.xml`)
2. **Import as Maven project**: IntelliJ should detect `pom.xml` and import automatically
3. **Set Project SDK**: File → Project Structure → Project → SDK → select JDK 21
4. **Enable annotation processing**: Settings → Build → Compiler → Annotation Processors → Enable
5. **Run configuration**: Create a new "Application" configuration:
   - Main class: `jcode.JCodeRepl`
   - Environment variables: `OPENAI_API_KEY=your-key-here`

### Eclipse

1. **Import**: File → Import → Maven → Existing Maven Projects → select `jcode/`
2. **Set JDK**: Right-click project → Properties → Java Build Path → Libraries → select JDK 21
3. **Run**: Right-click `JCodeRepl.java` → Run As → Java Application

### Visual Studio Code

1. Install the [Extension Pack for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-java-pack)
2. Open the `jcode/` folder in VS Code
3. The Java extensions will detect the Maven project and configure the classpath
4. Use the Run/Debug panel to launch `JCodeRepl`

---

## Verifying the Installation

### 1. Check the Build

```bash
# Windows
.\mvnw.cmd compile

# macOS / Linux
./mvnw compile
```

Expected: `BUILD SUCCESS` with no compilation errors.

### 2. Run Tests

```bash
# Windows
.\mvnw.cmd test

# macOS / Linux
./mvnw test
```

### 3. Launch jcode

```bash
# Windows
.\jcode.bat

# macOS / Linux
./mvnw exec:java
```

On successful startup, you should see:

```
jcode 0.1.0
Type /help for available commands.

jcode>
```

### 4. Test a Command

At the prompt, type:

```
jcode> /help
```

You should see the help output listing all available commands.

### 5. Test the AI Agent

```
jcode> say hello
```

You should receive a streaming response from the AI agent.

---

## Uninstallation

To completely remove jcode from your system:

1. **Delete the project directory**:

   ```bash
   # Windows
   rmdir /s /q D:\ideaprojects\jcode

   # macOS / Linux
   rm -rf ~/projects/jcode
   ```

2. **Remove cached dependencies** (optional):

   ```bash
   # Delete the local Maven repository cache for this project
   # Windows
   rmdir /s /q %USERPROFILE%\.m2\repository\io\agentscope

   # macOS / Linux
   rm -rf ~/.m2/repository/io/agentscope
   ```

3. **Unset environment variables** (if configured):

   Remove `OPENAI_API_KEY` and related variables from your shell profile or system environment.

---

## Next Steps

- **[Project Structure](PROJECT_STRUCTURE.md)** — Understand the codebase layout and architecture
- **[Deployment Guide](DEPLOYMENT.md)** — Deploy jcode in production environments
- **[Troubleshooting](TROUBLESHOOTING.md)** — Resolve common installation and runtime issues
- **[README](../README.md)** — Quick start guide and feature overview

---

*Last updated: 2026-06-03 | jcode 0.1.0-SNAPSHOT*
