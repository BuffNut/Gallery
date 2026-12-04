import glob
import json
import os

import yt_dlp


def _options(user_agent, cookie_file):
    options = {
        "quiet": True,
        "no_warnings": True,
        "noplaylist": True,
        "ignoreerrors": False,
        "socket_timeout": 25,
        "retries": 3,
        "fragment_retries": 5,
        "extractor_retries": 3,
        "file_access_retries": 2,
        "http_headers": {"User-Agent": user_agent} if user_agent else {},
    }
    if cookie_file and os.path.isfile(cookie_file):
        options["cookiefile"] = cookie_file
    return options


def inspect_formats(url, user_agent, cookie_file):
    try:
        with yt_dlp.YoutubeDL(_options(user_agent, cookie_file)) as ydl:
            info = ydl.extract_info(url, download=False)
        if not info:
            return json.dumps({"ok": False, "error": "The site did not return a video."})
        formats = []
        seen = set()
        for item in info.get("formats") or []:
            format_id = str(item.get("format_id") or "")
            if not format_id or format_id in seen:
                continue
            has_video = item.get("vcodec") not in (None, "none")
            has_audio = item.get("acodec") not in (None, "none")
            if not (has_video or has_audio) or not item.get("url"):
                continue
            seen.add(format_id)
            height = item.get("height")
            width = item.get("width")
            resolution = item.get("resolution") or (
                ("%sx%s" % (width, height)) if width and height else (("%sp" % height) if height else "")
            )
            formats.append({
                "format_id": format_id,
                "ext": item.get("ext") or "media",
                "resolution": resolution,
                "abr": item.get("abr"),
                "filesize": item.get("filesize") or item.get("filesize_approx"),
                "format_note": item.get("format_note") or item.get("format") or "",
                "has_video": has_video,
                "has_audio": has_audio,
                "height": height or 0,
                "tbr": item.get("tbr") or 0,
            })
        formats.sort(key=lambda row: (row["has_video"], row["has_audio"], row["height"], row["tbr"]), reverse=True)
        return json.dumps({"ok": True, "title": info.get("title") or "Video",
                           "thumbnail": info.get("thumbnail") or "", "formats": formats})
    except Exception as error:
        return json.dumps({"ok": False, "error": str(error)[:500]})


def download(url, format_id, output_dir, user_agent, cookie_file, progress_listener, referer=""):
    try:
        os.makedirs(output_dir, exist_ok=True)

        def on_progress(event):
            progress_listener.onProgress(
                int(event.get("downloaded_bytes") or 0),
                int(event.get("total_bytes") or event.get("total_bytes_estimate") or 0),
                float(event.get("speed") or 0),
                int(event.get("eta") or 0),
                str(event.get("status") or "downloading"),
            )

        options = _options(user_agent, cookie_file)
        if referer:
            options.setdefault("http_headers", {})["Referer"] = referer
        options.update({
            "format": format_id,
            "outtmpl": os.path.join(output_dir, "%(id)s.%(ext)s"),
            "progress_hooks": [on_progress],
            "continuedl": True,
            "overwrites": True,
            "quiet": True,
            "no_warnings": True,
        })
        with yt_dlp.YoutubeDL(options) as ydl:
            info = ydl.extract_info(url, download=True)
        candidates = [path for path in glob.glob(os.path.join(output_dir, "*"))
                      if os.path.isfile(path) and not path.endswith((".part", ".ytdl", ".json"))]
        if not candidates:
            prepared = ydl.prepare_filename(info) if info else ""
            if prepared and os.path.isfile(prepared):
                candidates = [prepared]
        if not candidates:
            return json.dumps({"ok": False, "error": "yt-dlp finished without producing a media file."})
        path = max(candidates, key=os.path.getmtime)
        return json.dumps({"ok": True, "path": path, "title": (info or {}).get("title") or "Video"})
    except Exception as error:
        return json.dumps({"ok": False, "error": str(error)[:500]})
