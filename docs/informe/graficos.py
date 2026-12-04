"""Color charts for the UNCP report. Data comes from the original report tables
(experiment of 2026-10-13) and from the repository itself (code size, tests)."""
import os
import subprocess
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib import font_manager
import numpy as np

HERE = Path(__file__).resolve().parent
OUT = HERE / "graficos"
OUT.mkdir(exist_ok=True)
ROOT = HERE.parent.parent

for f in ("Regular", "Bold", "Italic"):
    font_manager.fontManager.addfont(f"/usr/share/fonts/truetype/crosextra/Carlito-{f}.ttf")
plt.rcParams.update({
    "font.family": "Carlito", "font.size": 10.5, "pdf.fonttype": 42,
    "axes.spines.top": False, "axes.spines.right": False,
    "axes.edgecolor": "#5b6470", "axes.labelcolor": "#26313d",
    "xtick.color": "#26313d", "ytick.color": "#26313d",
    "axes.grid": True, "grid.color": "#e3e7ec", "grid.linewidth": 0.7, "axes.axisbelow": True,
})

GREEN, GOLD, DARK = "#2E6B1F", "#E9B500", "#1E2A24"
VIOLET, INDIGO, TEAL, AMBER = "#8B6CFF", "#5B4BDB", "#22C7B8", "#FFB547"
MODELS = ["Árbol de\ndecisión", "Extra\nTrees", "KNN", "Regresión\nlogística", "Random\nForest", "SVM\nradial"]
MODEL_COLORS = ["#9AA5B1", GREEN, TEAL, INDIGO, GOLD, VIOLET]

# Tabla 2-4 of the original report
ACC = [93.40, 97.80, 96.20, 96.60, 96.80, 96.80]
PREC = [93.65, 98.06, 96.44, 97.15, 97.06, 97.16]
F1 = [93.36, 97.78, 96.17, 96.53, 96.70, 96.79]
MCC = [0.9314, 0.9772, 0.9605, 0.9649, 0.9668, 0.9668]
CV_MEAN = [94.60, 97.65, 95.90, 95.60, 97.20, 96.25]
CV_SD = [0.88, 0.34, 0.42, 1.05, 0.45, 0.64]
ORDER = [88.40, 96.20, 93.80, 93.00, 95.20, 95.00]
FIT_S = [0.048, 3.417, 0.009, 0.143, 0.976, 0.077]
INF_MS = [0.0009, 0.5102, 0.0327, 0.0015, 0.0964, 0.0972]


def save(fig, name):
    fig.savefig(OUT / f"{name}.pdf", bbox_inches="tight")
    plt.close(fig)


def split_accuracy():
    fig, ax = plt.subplots(figsize=(6.4, 3.3))
    x = np.arange(len(MODELS)); w = 0.38
    b1 = ax.bar(x - w / 2, ACC, w, color=GREEN, label="Aleatoria estratificada")
    b2 = ax.bar(x + w / 2, ORDER, w, color=GOLD, label="Orden conservado por clase")
    for bars in (b1, b2):
        for b in bars:
            ax.text(b.get_x() + b.get_width() / 2, b.get_height() + 0.25, f"{b.get_height():.1f}".replace(".", ","),
                    ha="center", va="bottom", fontsize=8.5, color=DARK)
    ax.set_ylim(80, 100.5); ax.set_ylabel("Exactitud (%)")
    ax.set_xticks(x, MODELS); ax.grid(axis="x", visible=False)
    ax.legend(frameon=False, ncol=2, loc="upper center", bbox_to_anchor=(0.5, 1.13))
    save(fig, "fig-exactitud-separacion")


def metrics_heatmap():
    data = np.array([ACC, PREC, F1, [m * 100 for m in MCC]]).T
    fig, ax = plt.subplots(figsize=(6.4, 3.2))
    cmap = matplotlib.colors.LinearSegmentedColormap.from_list("uncp", ["#FFF6D6", "#BFD9A8", GREEN])
    im = ax.imshow(data, cmap=cmap, vmin=92.5, vmax=98.5, aspect="auto")
    cols = ["Exactitud", "Precisión macro", "F1 macro", "MCC × 100"]
    ax.set_xticks(range(4), cols); ax.set_yticks(range(6), [m.replace("\n", " ") for m in MODELS])
    ax.grid(False); ax.tick_params(length=0)
    for s in ax.spines.values(): s.set_visible(False)
    for i in range(6):
        for j in range(4):
            v = data[i, j]
            txt = f"{MCC[i]:.4f}" if j == 3 else f"{v:.2f}"
            ax.text(j, i, txt.replace(".", ","), ha="center", va="center", fontsize=9.5,
                    color="white" if v > 96.9 else DARK, fontweight="bold" if i == 1 else "normal")
    cb = fig.colorbar(im, ax=ax, fraction=0.035, pad=0.02); cb.outline.set_visible(False)
    cb.ax.tick_params(labelsize=8.5)
    save(fig, "fig-mapa-metricas")


def cv_dots():
    fig, ax = plt.subplots(figsize=(6.4, 3.0))
    y = np.arange(len(MODELS))[::-1]
    for yi, m, sd, c in zip(y, CV_MEAN, CV_SD, MODEL_COLORS):
        ax.plot([m - sd, m + sd], [yi, yi], color=c, lw=3.2, alpha=0.45, solid_capstyle="round")
        ax.scatter([m], [yi], s=70, color=c, zorder=3, edgecolor="white", linewidth=1.2)
        ax.text(m + sd + 0.12, yi, f"{m:.2f} ± {sd:.2f}".replace(".", ","), va="center", fontsize=9, color=DARK)
    ax.set_yticks(y, [m.replace("\n", " ") for m in MODELS]); ax.set_xlim(93, 99.6)
    ax.set_xlabel("Exactitud media en validación cruzada (%)"); ax.grid(axis="y", visible=False)
    save(fig, "fig-validacion-cruzada")


def cost_tradeoff():
    fig, ax = plt.subplots(figsize=(6.4, 3.4))
    for name, inf, acc, fit, c in zip(MODELS, INF_MS, ACC, FIT_S, MODEL_COLORS):
        ax.scatter(inf, acc, s=60 + 160 * np.sqrt(fit), color=c, alpha=0.75, edgecolor="white", linewidth=1.4, zorder=3)
        label = name.replace("\n", " ")
        dx, dy, ha = {"Extra Trees": (0.72, 0, "right"), "Random Forest": (0.8, 0.32, "right"),
                      "SVM radial": (1.3, -0.32, "left")}.get(label, (1.35, 0, "left"))
        ax.text(inf * dx, acc + dy, label, va="center", ha=ha, fontsize=9, color=DARK)
    ax.set_xscale("log"); ax.set_xlim(0.0004, 2.5); ax.set_ylim(92.8, 98.6)
    ax.set_xlabel("Inferencia por registro (ms, escala logarítmica)"); ax.set_ylabel("Exactitud (%)")
    ax.text(0.99, 0.03, "El área de cada punto es proporcional\nal tiempo de ajuste (s)", transform=ax.transAxes,
            ha="right", va="bottom", fontsize=8.5, color="#5b6470")
    save(fig, "fig-coste-exactitud")


def kotlin_lines(*parts):
    base = ROOT / "app/src/main/java/pe/uncp/senas"
    total = 0
    for p in parts:
        target = base / p
        files = [target] if target.is_file() else list(target.rglob("*.kt"))
        total += sum(len(f.read_text(encoding="utf-8").splitlines()) for f in files)
    return total


def code_donut():
    groups = [
        ("Interfaz (Compose)", kotlin_lines("ui"), VIOLET),
        ("Datos (Room y DataStore)", kotlin_lines("data/local", "data/preferences", "data/repository"), INDIGO),
        ("Dominio", kotlin_lines("domain"), TEAL),
        ("Traductor (ML y cámara)", kotlin_lines("ml", "camera", "TranslatorViewModel.kt"), GREEN),
        ("Servicios nativos", kotlin_lines("notifications", "speech", "util", "security"), AMBER),
        ("Entrada y catálogo", kotlin_lines("MainActivity.kt", "LspApplication.kt", "data/Alphabet.kt", "data/TextSigns.kt"), GOLD),
    ]
    vals = [g[1] for g in groups]; total = sum(vals)
    fig, ax = plt.subplots(figsize=(6.4, 3.0))
    ax.pie(vals, colors=[g[2] for g in groups], startangle=90, counterclock=False,
           wedgeprops=dict(width=0.36, edgecolor="white", linewidth=2))
    ax.text(0, 0.08, f"{total:,}".replace(",", " "), ha="center", va="center", fontsize=17, fontweight="bold", color=DARK)
    ax.text(0, -0.18, "líneas Kotlin", ha="center", va="center", fontsize=9, color="#5b6470")
    labels = [f"{g[0]}: {g[1]:,} ({g[1] / total:.0%})".replace(",", " ") for g in groups]
    ax.legend(labels, loc="center left", bbox_to_anchor=(1.0, 0.5), frameon=False, fontsize=9.5)
    ax.set_aspect("equal")
    save(fig, "fig-codigo-capas")
    return total


def tests_lollipop():
    test_dir = ROOT / "app/src/test/java"
    suites = {}
    for f in test_dir.rglob("*Test.kt"):
        suites[f.stem] = f.read_text(encoding="utf-8").count("@Test")
    labels = {
        "ParityTest": "Paridad del modelo Extra Trees", "TextSignsTest": "Texto a señas",
        "AuthSecurityTest": "Seguridad de contraseñas y DNI", "AuthRepositoryTest": "Registro e inicio de sesión",
        "DomainLogicTest": "Racha, dominio y recordatorios", "RepositoryFlowTest": "Historial y práctica en Room",
        "SmallScreenUiVerificationTest": "Interfaz en 360 dp", "DocumentationScreenshotsTest": "Render de pantallas",
        "AuthFormConfigChangeTest": "Contraseña al recrear pantalla",
    }
    color = {"ParityTest": GREEN, "TextSignsTest": GREEN, "AuthSecurityTest": AMBER, "AuthRepositoryTest": AMBER, "AuthFormConfigChangeTest": AMBER,
             "DomainLogicTest": TEAL, "RepositoryFlowTest": INDIGO, "SmallScreenUiVerificationTest": VIOLET,
             "DocumentationScreenshotsTest": VIOLET}
    items = sorted(suites.items(), key=lambda kv: kv[1])
    fig, ax = plt.subplots(figsize=(6.4, 3.0))
    for i, (k, v) in enumerate(items):
        ax.plot([0, v], [i, i], color=color.get(k, GREEN), lw=2.4, alpha=0.55)
        ax.scatter([v], [i], s=80, color=color.get(k, GREEN), zorder=3, edgecolor="white", linewidth=1.2)
        ax.text(v + 0.35, i, str(v), va="center", fontsize=9.5, color=DARK, fontweight="bold")
    ax.set_yticks(range(len(items)), [labels.get(k, k) for k, _ in items])
    ax.set_xlim(0, max(suites.values()) + 1.5); ax.set_xlabel("Pruebas automatizadas por suite")
    ax.grid(axis="y", visible=False)
    save(fig, "fig-pruebas")
    return sum(suites.values()), len(suites)


if __name__ == "__main__":
    split_accuracy(); metrics_heatmap(); cv_dots(); cost_tradeoff()
    total = code_donut(); tests, suites = tests_lollipop()
    print(f"kotlin_lines={total} tests={tests} suites={suites}")
