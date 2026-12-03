// A pad to draw one's signature with a mouse, a finger or a stylus (Account.jsx). The ink is dark on a
// white pad, whatever the theme, like on paper; what is saved is a PNG cut to the strokes, transparent
// around them, so it sits on the PDFs' signature lines (SignatureService on the backend).
//
//   <SignaturePad ref={pad} onInk={(drawn) => …} />
//   pad.current.clear()        wipes it
//   pad.current.toDataUrl()    "data:image/png;base64,…", or null while nothing is drawn
import { useEffect, useImperativeHandle, useRef } from "react";

const INK = "#10223f";
const LINE = 2.4;       // CSS pixels
const PADDING = 6;      // kept around the strokes, CSS pixels
const MAX_WIDTH = 900;  // the saved PNG's width at most, in pixels

export default function SignaturePad({ ref, onInk, disabled = false }) {
    const canvas = useRef(null);
    const drawing = useRef(false);
    const last = useRef(null);
    // the strokes' bounds, in canvas pixels; null while nothing is drawn
    const bounds = useRef(null);

    // the canvas at the screen's resolution, as wide as its box
    useEffect(() => {
        const c = canvas.current;
        const ratio = window.devicePixelRatio || 1;
        const { width, height } = c.getBoundingClientRect();
        c.width = Math.round(width * ratio);
        c.height = Math.round(height * ratio);
        const ctx = c.getContext("2d");
        ctx.scale(ratio, ratio);
        ctx.lineCap = "round";
        ctx.lineJoin = "round";
        ctx.lineWidth = LINE;
        ctx.strokeStyle = INK;
    }, []);

    const point = (e) => {
        const rect = canvas.current.getBoundingClientRect();
        return { x: e.clientX - rect.left, y: e.clientY - rect.top };
    };
    const grow = ({ x, y }) => {
        const ratio = window.devicePixelRatio || 1;
        const px = x * ratio, py = y * ratio;
        const b = bounds.current;
        bounds.current = b ? { minX: Math.min(b.minX, px), minY: Math.min(b.minY, py), maxX: Math.max(b.maxX, px), maxY: Math.max(b.maxY, py) }
            : { minX: px, minY: py, maxX: px, maxY: py };
    };

    const down = (e) => {
        if (disabled) return;
        e.preventDefault();
        canvas.current.setPointerCapture(e.pointerId);
        drawing.current = true;
        const p = point(e);
        last.current = p;
        // a tap leaves a dot
        const ctx = canvas.current.getContext("2d");
        ctx.beginPath();
        ctx.arc(p.x, p.y, LINE / 2, 0, Math.PI * 2);
        ctx.fillStyle = INK;
        ctx.fill();
        grow(p);
    };
    const move = (e) => {
        if (!drawing.current) return;
        const p = point(e);
        const ctx = canvas.current.getContext("2d");
        ctx.beginPath();
        ctx.moveTo(last.current.x, last.current.y);
        ctx.lineTo(p.x, p.y);
        ctx.stroke();
        last.current = p;
        grow(p);
    };
    const up = () => {
        if (!drawing.current) return;
        drawing.current = false;
        onInk?.(true);
    };

    useImperativeHandle(ref, () => ({
        clear() {
            const c = canvas.current;
            c.getContext("2d").clearRect(0, 0, c.width, c.height);
            bounds.current = null;
            onInk?.(false);
        },
        // the strokes, cut out with a little margin and scaled down to MAX_WIDTH
        toDataUrl() {
            const b = bounds.current;
            if (!b) return null;
            const c = canvas.current;
            const ratio = window.devicePixelRatio || 1;
            const pad = PADDING * ratio + LINE * ratio;
            const x = Math.max(0, Math.floor(b.minX - pad));
            const y = Math.max(0, Math.floor(b.minY - pad));
            const w = Math.min(c.width, Math.ceil(b.maxX + pad)) - x;
            const h = Math.min(c.height, Math.ceil(b.maxY + pad)) - y;
            const scale = Math.min(1, MAX_WIDTH / w);
            const out = document.createElement("canvas");
            out.width = Math.max(20, Math.round(w * scale));
            out.height = Math.max(20, Math.round(h * scale));
            out.getContext("2d").drawImage(c, x, y, w, h, 0, 0, out.width, out.height);
            return out.toDataURL("image/png");
        },
    }), [onInk]);

    return (
        <canvas ref={canvas} aria-label="Zone de signature : dessinez votre signature"
            onPointerDown={down} onPointerMove={move} onPointerUp={up} onPointerCancel={up}
            className={`block h-44 w-full touch-none rounded-sm border border-dashed border-input bg-white ${disabled ? "opacity-60" : "cursor-crosshair"}`} />
    );
}
