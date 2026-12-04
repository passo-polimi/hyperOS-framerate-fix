import argparse
import os
import json
import re
from pathlib import Path

DEFAULT_OUTPUT_DIR = Path(__file__).resolve().parent / "debug_session"

def parse_framestats(framestats_path):
    if not os.path.exists(framestats_path):
        return None
    with open(framestats_path, "r", encoding="utf-8", errors="replace") as f:
        content = f.read()

    stats = {
        "total_frames": 0,
        "janky_frames": 0,
        "jank_percent": 0.0,
        "percentile_50": 0,
        "percentile_90": 0,
        "percentile_95": 0,
        "percentile_99": 0,
        "missed_vsync": 0,
        "high_input_latency": 0,
        "slow_ui_thread": 0,
        "slow_draw": 0,
        "frames_over_8ms": 0,
        "frames_over_16ms": 0,
        "frames_over_33ms": 0,
        "frames_over_50ms": 0,
        "max_frame_duration_ms": 0.0,
        "frame_durations_ms": []
    }

    for line in content.splitlines():
        line = line.strip()
        if "Total frames rendered:" in line:
            m = re.search(r"Total frames rendered:\s*(\d+)", line)
            if m: stats["total_frames"] = int(m.group(1))
        elif "Janky frames:" in line and "(" in line:
            m = re.search(r"Janky frames:\s*(\d+)\s*\(([\d\.]+)%\)", line)
            if m:
                stats["janky_frames"] = int(m.group(1))
                stats["jank_percent"] = float(m.group(2))
        elif "50th percentile:" in line:
            m = re.search(r"50th percentile:\s*(\d+)ms", line)
            if m: stats["percentile_50"] = int(m.group(1))
        elif "90th percentile:" in line:
            m = re.search(r"90th percentile:\s*(\d+)ms", line)
            if m: stats["percentile_90"] = int(m.group(1))
        elif "95th percentile:" in line:
            m = re.search(r"95th percentile:\s*(\d+)ms", line)
            if m: stats["percentile_95"] = int(m.group(1))
        elif "99th percentile:" in line:
            m = re.search(r"99th percentile:\s*(\d+)ms", line)
            if m: stats["percentile_99"] = int(m.group(1))
        elif "Number Missed Vsync:" in line:
            m = re.search(r"Number Missed Vsync:\s*(\d+)", line)
            if m: stats["missed_vsync"] = int(m.group(1))
        elif "Number High input latency:" in line:
            m = re.search(r"Number High input latency:\s*(\d+)", line)
            if m: stats["high_input_latency"] = int(m.group(1))
        elif "Number Slow UI thread:" in line:
            m = re.search(r"Number Slow UI thread:\s*(\d+)", line)
            if m: stats["slow_ui_thread"] = int(m.group(1))
        elif "Number Slow issue draw commands:" in line:
            m = re.search(r"Number Slow issue draw commands:\s*(\d+)", line)
            if m: stats["slow_draw"] = int(m.group(1))

    # Parse PROFILEDATA table
    if "---PROFILEDATA---" in content:
        parts = content.split("---PROFILEDATA---")
        if len(parts) >= 3:
            csv_lines = parts[1].strip().splitlines()
            if len(csv_lines) > 1:
                header = [h.strip() for h in csv_lines[0].split(",") if h.strip()]
                # Find column indices
                try:
                    intended_idx = header.index("IntendedVsync")
                    completed_idx = header.index("FrameCompleted")
                    for row_str in csv_lines[1:]:
                        row = [c.strip() for c in row_str.split(",") if c.strip()]
                        if len(row) > max(intended_idx, completed_idx):
                            intended = int(row[intended_idx])
                            completed = int(row[completed_idx])
                            duration_ns = completed - intended
                            duration_ms = duration_ns / 1_000_000.0
                            if duration_ms > 0:
                                stats["frame_durations_ms"].append(duration_ms)
                                if duration_ms > stats["max_frame_duration_ms"]:
                                    stats["max_frame_duration_ms"] = duration_ms
                                if duration_ms > 8.33:
                                    stats["frames_over_8ms"] += 1
                                if duration_ms > 16.66:
                                    stats["frames_over_16ms"] += 1
                                if duration_ms > 33.33:
                                    stats["frames_over_33ms"] += 1
                                if duration_ms > 50.0:
                                    stats["frames_over_50ms"] += 1
                except Exception as e:
                    pass

    return stats

def parse_samples(samples_path):
    if not os.path.exists(samples_path):
        return []
    with open(samples_path, "r", encoding="utf-8") as f:
        return json.load(f)

def generate_report(output_dir=str(DEFAULT_OUTPUT_DIR), device_name="Xiaomi HyperOS"):
    samples_path = os.path.join(output_dir, "samples.json")
    framestats_path = os.path.join(output_dir, "framestats.txt")
    logcat_path = os.path.join(output_dir, "logcat_filtered.txt")
    report_path = os.path.join(output_dir, "session_report.md")

    samples = parse_samples(samples_path)
    framestats = parse_framestats(framestats_path)

    # Thermal analysis
    skin_temps = []
    cpu_max_temps = []
    cpu_freq_averages = []

    for s in samples:
        t = s.get("thermal", {})
        temps = t.get("temps", {})
        if "skin" in temps:
            skin_temps.append(temps["skin"])
        cpu_t = [v for k, v in temps.items() if k.startswith("CPU")]
        if cpu_t:
            cpu_max_temps.append(max(cpu_t))
        freqs = s.get("cpu_freqs_mhz", [])
        if freqs:
            cpu_freq_averages.append(sum(freqs) / len(freqs))

    report = []
    report.append(f"# Report di Analisi Live Performance ({device_name})\n")
    
    if samples:
        duration = round(samples[-1]["elapsed_sec"], 1)
        report.append(f"- **Durata sessione monitorata**: {duration} secondi (~{round(duration/60, 1)} minuti)")
        report.append(f"- **Campioni hardware registrati**: {len(samples)} campioni (1 per secondo)\n")
    
    # 1. Framerate & Jank Analysis
    report.append("## 1. Analisi Rendering e Frametime (Target: 120 FPS / 8.33ms)")
    if framestats and framestats["total_frames"] > 0:
        total = framestats["total_frames"]
        janky = framestats["janky_frames"]
        jank_pct = framestats["jank_percent"]
        p50 = framestats["percentile_50"]
        p90 = framestats["percentile_90"]
        p95 = framestats["percentile_95"]
        p99 = framestats["percentile_99"]
        
        report.append(f"- **Frame totali renderizzati**: {total}")
        report.append(f"- **Frame janky (stutter)**: **{janky} ({jank_pct}%)**")
        report.append(f"- **Percentile 50 (Mediana)**: {p50} ms (Target 120Hz: ≤ 8.3ms)")
        report.append(f"- **Percentile 90**: {p90} ms")
        report.append(f"- **Percentile 95**: {p95} ms")
        report.append(f"- **Percentile 99 (Worst 1%)**: **{p99} ms** (Micro-freeze visibile)")
        report.append(f"- **V-Sync persi (Missed Vsync)**: {framestats['missed_vsync']}")
        report.append(f"- **Eventi High Input Latency**: {framestats['high_input_latency']}")
        report.append(f"- **Blocchi UI Thread**: {framestats['slow_ui_thread']}")
        report.append(f"- **Frame > 16.6ms (sotto 60 FPS)**: {framestats['frames_over_16ms']}")
        report.append(f"- **Frame > 50.0ms (freeze evidenti)**: {framestats['frames_over_50ms']}")
        if framestats['max_frame_duration_ms'] > 0:
            report.append(f"- **Picco massimo di durata singolo frame**: **{round(framestats['max_frame_duration_ms'], 1)} ms**")
    else:
        report.append("*Nessun dato framestats registrato o gioco non renderizzato durante la sessione.*")

    # 2. Thermal & CPU Throttling
    report.append("\n## 2. Profilo Termico e Frequenze CPU")
    if skin_temps:
        report.append(f"- **Temperatura Skin (scocca)**: Iniziale: {round(skin_temps[0], 1)}°C | Picco: **{round(max(skin_temps), 1)}°C** | Finale: {round(skin_temps[-1], 1)}°C")
    if cpu_max_temps:
        report.append(f"- **Temperatura Max CPU Core**: Picco: **{round(max(cpu_max_temps), 1)}°C**")
    if cpu_freq_averages:
        report.append(f"- **Frequenza media core**: Iniziale: {int(cpu_freq_averages[0])} MHz | Minima: **{int(min(cpu_freq_averages))} MHz** | Massima: {int(max(cpu_freq_averages))} MHz")

    # 3. SurfaceFlinger & LTPO Refresh Rate
    report.append("\n## 3. Comportamento Display LTPO e SurfaceFlinger")
    sf_rates = [s.get("surface_flinger", {}).get("cur_fps") for s in samples if s.get("surface_flinger", {}).get("cur_fps")]
    ddic_modes = set([s.get("surface_flinger", {}).get("ddic_min_fps") for s in samples if s.get("surface_flinger", {}).get("ddic_min_fps") is not None])
    
    if sf_rates:
        min_rate = min(sf_rates)
        max_rate = max(sf_rates)
        report.append(f"- **Refresh rate effettivo SurfaceFlinger**: Min: {min_rate} Hz | Max: {max_rate} Hz")
    if ddic_modes:
        report.append(f"- **Modalità Driver Pannello (DDIC Min FPS)**: {list(ddic_modes)}")

    # 4. Root Cause Analysis
    report.append("\n## 4. Diagnosi e Causa Radice dei Drop")
    
    causes = []
    if framestats and framestats["percentile_99"] > 50:
        causes.append("⚠️ **Spike di latenza isolati (99th percentile elevato)**: Presenti freeze sporadici.")
    if skin_temps and max(skin_temps) >= 45.0:
        causes.append("🔥 **Thermal Throttling / Joyose Guard**: La temperatura della scocca supera i 45°C. Il demone `joyose` e `mi_thermald` attivano algoritmi aggressivi di limitazione del framerate e blocco clock per contenere il calore.")
    if 1 in ddic_modes:
        causes.append("📱 **LTPO Downshifting (1Hz DDIC Mode)**: Il display utilizza `ddic_min_fps=1`. Quando l'utente non tocca lo schermo per qualche secondo, il pannello LTPO collassa verso frequenze minime, e alla prima interazione successiva (es. posizionamento carta o animazione) impiega millisecondi preziosi a risalire a 120Hz, generando un micro-freeze avvertibile.")
    if framestats and framestats["high_input_latency"] > 20:
        causes.append("👆 **Accodamento Input Touch (High Input Latency)**: Il motore di gioco di Clash Royale accumula eventi touch mentre il thread di rendering o il demone termico ritardano la sincronizzazione VSYNC.")

    if causes:
        for c in causes:
            report.append(f"- {c}")
    else:
        report.append("- Nessuna anomalia critica rilevata.")

    # 5. Soluzioni Consigliate
    report.append("\n## 5. Azioni Risolutive Suggerite")
    report.append("1. **Disattivazione/Sospensione di Joyose**: `pm disable-user --user 0 com.xiaomi.joyose` o rimozione temporanea dei limiti termici.")
    report.append("2. **Forzatura LTPO a 120Hz fisso**: Bloccare il refresh rate hardware a 120Hz costanti senza discesa ad 1Hz.")
    report.append("3. **Game Turbo Performance Mode**: Verificare che in HyperOS Game Turbo il gioco sia impostato su 'Prestazioni elevate' e framerate '120 FPS'.")

    final_report = "\n".join(report)
    with open(report_path, "w", encoding="utf-8") as f:
        f.write(final_report)

    print(f"Report generato con successo: {report_path}")
    return final_report

def parse_args():
    parser = argparse.ArgumentParser(
        description="Analyze captured ADB telemetry and gfxinfo framestats sessions."
    )
    parser.add_argument(
        "--output-dir",
        default=str(DEFAULT_OUTPUT_DIR),
        help=f"Directory containing samples.json and framestats.txt (default: {DEFAULT_OUTPUT_DIR}).",
    )
    parser.add_argument(
        "--device-name",
        default="Xiaomi HyperOS",
        help="Device label shown in the generated markdown report header (default: Xiaomi HyperOS).",
    )
    return parser.parse_args()


def main():
    args = parse_args()
    generate_report(output_dir=args.output_dir, device_name=args.device_name)


if __name__ == "__main__":
    main()
