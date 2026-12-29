#!/usr/bin/env python3
"""Summarize observational Android gfxinfo framestats + meminfo evidence.

Does not enforce FPS thresholds: emulator timing is not production-device FPS.
Missing/malformed samples are explicitly marked unavailable, never reported as zero.
"""

import argparse
import json
import math
import re
from pathlib import Path


def percentile(sorted_values, fraction):
    if not sorted_values:
        return None
    index = (len(sorted_values) - 1) * fraction
    lower = int(index)
    upper = min(lower + 1, len(sorted_values) - 1)
    return round(sorted_values[lower] + (sorted_values[upper] - sorted_values[lower]) * (index - lower), 2)


def read_frames(raw, refresh_hz=None):
    in_profile = False
    fields = None
    durations_ms = []
    discarded_rows = 0
    excluded_flagged_rows = 0
    profile_sections = 0
    for line_text in raw.splitlines():
        line = line_text.strip()
        if line == '---PROFILEDATA---':
            in_profile = not in_profile
            fields = None
            if in_profile:
                profile_sections += 1
            continue
        if not in_profile:
            continue
        if line.startswith('Flags,'):
            fields = {field.strip(): n for n, field in enumerate(line.split(','))}
            continue
        if not line or fields is None:
            continue
        if not {'Flags', 'IntendedVsync', 'FrameCompleted'} <= fields.keys():
            discarded_rows += 1
            continue
        columns = line.split(',')
        try:
            flags = int(columns[fields['Flags']])
            start = int(columns[fields['IntendedVsync']])
            end = int(columns[fields['FrameCompleted']])
        except (ValueError, IndexError):
            discarded_rows += 1
            continue
        # Android gfxinfo documents only Flags=0 as eligible for frame timings.
        # Every nonzero flag denotes a special/outlier/skipped frame and must
        # be excluded to avoid misleading tail percentiles.
        if flags != 0:
            excluded_flagged_rows += 1
            continue
        duration_ns = end - start
        if start <= 0 or duration_ns <= 0 or duration_ns >= 100_000_000_000:
            discarded_rows += 1
            continue
        durations_ms.append(duration_ns / 1_000_000)
    durations_ms.sort()
    count = len(durations_ms)
    summary = {
        'status': 'ok' if count else 'no_eligible_frames' if profile_sections else 'no_profiledata',
        'profile_sections': profile_sections,
        'frames': count,
        # Fewer than 60 eligible frames is a warning about diagnostic sample
        # size, not a rendering regression or a release-quality FPS gate.
        'sample_quality': 'unavailable' if not count else 'limited_under_60_frames' if count < 60 else 'observational',
        'discarded_rows': discarded_rows,
        'excluded_flagged_rows': excluded_flagged_rows,
        'p50_ms': percentile(durations_ms, .50),
        'p90_ms': percentile(durations_ms, .90),
        'p95_ms': percentile(durations_ms, .95),
        'max_ms': round(durations_ms[-1], 2) if count else None,
        # A diagnostic 60 Hz threshold, NOT a device-calibrated jank metric.
        'over_16_67ms': sum(ms > 16.67 for ms in durations_ms) if count else None,
        'over_16_67ms_pct': round(100 * sum(ms > 16.67 for ms in durations_ms) / count, 2) if count else None,
    }
    if refresh_hz is not None:
        interval_ms = 1000 / refresh_hz
        beyond = sum(ms > interval_ms for ms in durations_ms) if count else None
        summary['refresh_budget'] = {
            'reported_hz': refresh_hz,
            'interval_ms': round(interval_ms, 3),
            'over_interval_frames': beyond,
            'over_interval_pct': round(100 * beyond / count, 2) if count else None,
        }
    return summary


def read_total_pss_kb(raw):
    # Android changes meminfo layout across API levels. App Summary has
    # `TOTAL: ...`; the detailed table has `TOTAL ...`; either is in KiB.
    for pattern in (r'^\s*TOTAL:\s*([\d,]+)(?:\s|$)',
                    r'^\s*TOTAL\s+([\d,]+)(?:\s|$)',
                    r'^\s*TOTAL PSS:\s*([\d,]+)(?:\s|$)'):
        match = re.search(pattern, raw, re.MULTILINE)
        if match:
            return int(match.group(1).replace(',', ''))
    return None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--gfxinfo', type=Path, required=True)
    parser.add_argument('--meminfo', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--source', choices=('emulator', 'device'), default='emulator')
    parser.add_argument('--refresh-hz', type=float, help='Observed display refresh rate for a fixed-rate sample.')

    args = parser.parse_args()
    if args.refresh_hz is not None and (not math.isfinite(args.refresh_hz) or not 1 <= args.refresh_hz <= 1000):
        parser.error('--refresh-hz must be between 1 and 1000')

    gfx = args.gfxinfo.read_text(errors='replace') if args.gfxinfo.is_file() else ''
    mem = args.meminfo.read_text(errors='replace') if args.meminfo.is_file() else ''
    summary = {
        'schema': 1,
        'source': 'android-device-observational' if args.source == 'device' else 'android-emulator-api35-debug-observational',
        'frame_duration_definition': 'FrameCompleted - IntendedVsync, ms',
        'frame_timings': read_frames(gfx, args.refresh_hz),
        'memory': {'total_pss_kb': read_total_pss_kb(mem)},
        'limitations': (
            'Frame completion latency is not display FPS or Android jank classification; compare matched runs only.'
            if args.source == 'device' else
            'Emulator timing is not device FPS; different hardware/builds cannot be compared directly.'
        ),
    }
    args.output.write_text(json.dumps(summary, indent=2, sort_keys=True) + '\n')
    print('PERF_EVIDENCE=' + json.dumps({
        'frames': summary['frame_timings']['frames'],
        'sample_quality': summary['frame_timings']['sample_quality'],
        'excluded_flagged_rows': summary['frame_timings']['excluded_flagged_rows'],
        'p95_ms': summary['frame_timings']['p95_ms'],
        'status': summary['frame_timings']['status'],
        'total_pss_kb': summary['memory']['total_pss_kb'],
    }, sort_keys=True))


if __name__ == '__main__':
    main()
