import argparse
import json
import os
import shutil
import subprocess
import time
from datetime import datetime
from pathlib import Path

DEFAULT_PACKAGE = "com.supercell.clashroyale"
DEFAULT_OUTPUT_DIR = Path(__file__).resolve().parent / "debug_session"


def resolve_adb(adb_arg=None):
    return adb_arg or os.environ.get("ADB_PATH") or shutil.which("adb") or "adb"


def resolve_serial(serial_arg=None):
    return serial_arg or os.environ.get("ANDROID_SERIAL") or None


def run_adb(cmd_args, adb_path="adb", device_serial=None):
    cmd = [adb_path]
    if device_serial:
        cmd.extend(["-s", device_serial])
    cmd.extend(cmd_args)
    try:
        res = subprocess.run(
            cmd,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
            timeout=10,
        )
        return res.stdout
    except Exception:
        return ""


def get_cpu_frequencies(adb_path="adb", device_serial=None):
    out = run_adb(
        ["shell", "cat /sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq 2>/dev/null"],
        adb_path=adb_path,
        device_serial=device_serial,
    )
    freqs = []
    for line in out.strip().splitlines():
        line = line.strip()
        if line.isdigit():
            freqs.append(int(line) // 1000)  # MHz
    return freqs


def get_thermal_info(adb_path="adb", device_serial=None):
    out = run_adb(
        ["shell", "dumpsys thermalservice"],
        adb_path=adb_path,
        device_serial=device_serial,
    )
    temps = {}
    thermal_status = 0
    for line in out.splitlines():
        line = line.strip()
        if "Thermal Status:" in line:
            parts = line.split(":")
            if len(parts) > 1 and parts[1].strip().isdigit():
                thermal_status = int(parts[1].strip())
        if "Temperature{" in line and "mValue=" in line and "mName=" in line:
            # Temperature{mValue=75.7, mType=0, mName=CPU0, mStatus=0}
            try:
                val_str = line.split("mValue=")[1].split(",")[0].strip()
                name_str = line.split("mName=")[1].split(",")[0].strip()
                temps[name_str] = float(val_str)
            except Exception:
                pass
    return {
        "status": thermal_status,
        "temps": temps,
    }


def get_surface_flinger_info(adb_path="adb", device_serial=None):
    out = run_adb(
        ["shell", "dumpsys SurfaceFlinger"],
        adb_path=adb_path,
        device_serial=device_serial,
    )
    sf_fps = None
    ddic_min = None
    active_mode = None
    cur_fps = None

    for line in out.splitlines():
        line = line.strip()
        if "activeMode=" in line and sf_fps is None:
            active_mode = line
            if "sf_fps=" in line:
                try:
                    sf_fps = int(line.split("sf_fps=")[1].split(",")[0].strip())
                except Exception:
                    pass
            if "ddic_min_fps=" in line:
                try:
                    ddic_min = int(line.split("ddic_min_fps=")[1].split(",")[0].strip())
                except Exception:
                    pass
        if "FPS min:" in line:
            # FPS min:120 max:120 cur:120
            try:
                cur_fps = int(line.split("cur:")[1].split(" ")[0].strip())
            except Exception:
                pass

    return {
        "sf_fps": sf_fps,
        "ddic_min_fps": ddic_min,
        "cur_fps": cur_fps,
        "mode_raw": active_mode,
    }


def get_top_cpu(adb_path="adb", device_serial=None):
    out = run_adb(
        ["shell", "top -b -n 1 -s 9 -m 5"],
        adb_path=adb_path,
        device_serial=device_serial,
    )
    lines = [l.strip() for l in out.splitlines() if l.strip()]
    return lines[:10]


def parse_args():
    parser = argparse.ArgumentParser(
        description="Live ADB telemetry collector for HyperOS 120Hz frame rate analysis."
    )
    parser.add_argument(
        "--adb",
        default=None,
        help="Path to the adb executable (defaults to ADB_PATH env var or 'adb' on PATH).",
    )
    parser.add_argument(
        "--serial",
        default=None,
        help="Target ADB device serial (defaults to ANDROID_SERIAL env var or single connected device).",
    )
    parser.add_argument(
        "--package",
        default=DEFAULT_PACKAGE,
        help=f"Target Android package name for gfxinfo capture (default: {DEFAULT_PACKAGE}).",
    )
    parser.add_argument(
        "--output-dir",
        default=str(DEFAULT_OUTPUT_DIR),
        help=f"Directory where session telemetry files are saved (default: {DEFAULT_OUTPUT_DIR}).",
    )
    parser.add_argument(
        "--interval",
        type=float,
        default=1.0,
        help="Sampling interval in seconds (default: 1.0).",
    )
    return parser.parse_args()


def main():
    args = parse_args()
    adb_path = resolve_adb(args.adb)
    device_serial = resolve_serial(args.serial)
    package_name = args.package
    output_dir = str(Path(args.output_dir))
    stop_flag = os.path.join(output_dir, "stop.flag")

    os.makedirs(output_dir, exist_ok=True)
    if os.path.exists(stop_flag):
        try:
            os.remove(stop_flag)
        except Exception:
            pass

    print(f"[{datetime.now().strftime('%H:%M:%S')}] Inizializzazione sessione di monitoraggio...")

    # 1. Reset frame statistics and clear logcat
    run_adb(["shell", f"dumpsys gfxinfo {package_name} reset"], adb_path=adb_path, device_serial=device_serial)
    run_adb(["shell", "logcat -c"], adb_path=adb_path, device_serial=device_serial)

    start_time = time.time()
    samples = []

    status_file = os.path.join(output_dir, "status.json")
    with open(status_file, "w", encoding="utf-8") as f:
        json.dump({"status": "RUNNING", "started_at": datetime.now().isoformat()}, f)

    print(f"[{datetime.now().strftime('%H:%M:%S')}] MONITORING ATTIVO! Puoi avviare la partita.")
    print("Premi Ctrl+C o crea il file 'stop.flag' per terminare la sessione.")

    try:
        sample_idx = 0
        while not os.path.exists(stop_flag):
            now_ts = time.time()
            elapsed = now_ts - start_time

            freqs = get_cpu_frequencies(adb_path=adb_path, device_serial=device_serial)
            thermal = get_thermal_info(adb_path=adb_path, device_serial=device_serial)
            sf = get_surface_flinger_info(adb_path=adb_path, device_serial=device_serial)

            sample_data = {
                "sample": sample_idx,
                "timestamp": now_ts,
                "elapsed_sec": round(elapsed, 2),
                "cpu_freqs_mhz": freqs,
                "thermal": thermal,
                "surface_flinger": sf,
            }
            samples.append(sample_data)

            # Print heart-beat status every 5 seconds
            if sample_idx % 5 == 0:
                skin = thermal["temps"].get("skin", "N/A")
                cpu_max = max(freqs) if freqs else "N/A"
                print(
                    f"[{datetime.now().strftime('%H:%M:%S')}] T+{int(elapsed)}s | Skin: {skin}°C | CPU Max: {cpu_max}MHz | SF Cur: {sf.get('cur_fps')}fps"
                )

            sample_idx += 1
            time.sleep(args.interval)

    except KeyboardInterrupt:
        print("\nInterruzione manuale ricevuta. Raccolta dati finali...")

    end_time = time.time()
    total_duration = end_time - start_time
    print(f"[{datetime.now().strftime('%H:%M:%S')}] Fine sessione ({round(total_duration, 1)}s). Estrazione metriche finali...")

    # 2. Capture final framestats
    framestats_raw = run_adb(
        ["shell", f"dumpsys gfxinfo {package_name} framestats"],
        adb_path=adb_path,
        device_serial=device_serial,
    )

    # 3. Capture relevant logcat
    logcat_raw = run_adb(
        ["shell", "logcat -d -v time -t 2000 | grep -iE 'SurfaceFlinger|Choreographer|PowerKeeper|joyose|mi_thermald|ThermalEngine|OpenGLRenderer|Adreno'"],
        adb_path=adb_path,
        device_serial=device_serial,
    )

    # 4. Save raw files
    with open(os.path.join(output_dir, "samples.json"), "w", encoding="utf-8") as f:
        json.dump(samples, f, indent=2)

    with open(os.path.join(output_dir, "framestats.txt"), "w", encoding="utf-8") as f:
        f.write(framestats_raw)

    with open(os.path.join(output_dir, "logcat_filtered.txt"), "w", encoding="utf-8") as f:
        f.write(logcat_raw)

    with open(status_file, "w", encoding="utf-8") as f:
        json.dump(
            {
                "status": "COMPLETED",
                "duration_sec": total_duration,
                "total_samples": len(samples),
                "completed_at": datetime.now().isoformat(),
            },
            f,
            indent=2,
        )

    print(f"[{datetime.now().strftime('%H:%M:%S')}] Dati salvati in: {output_dir}")
    print("Avvio elaborazione del report di diagnostica...")


if __name__ == "__main__":
    main()
