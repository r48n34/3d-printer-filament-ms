export type StockTone = "accent" | "warning" | "danger" | "muted";

interface StockMeterProps {
    value: number;
    label: string;
    valueText: string;
    tone?: StockTone;
    className?: string;
}

export function StockMeter({
    value,
    label,
    valueText,
    tone = "accent",
    className = "",
}: StockMeterProps) {
    const clamped = Math.max(0, Math.min(100, value));

    return (
        <div
            className={`stock-meter stock-meter--${tone}${className ? ` ${className}` : ""}`}
            role="progressbar"
            aria-label={label}
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={Math.round(clamped)}
            aria-valuetext={valueText}
        >
            {clamped > 0 ? (
                <span
                    className="stock-meter-fill"
                    style={{ width: `${clamped}%` }}
                />
            ) : null}
        </div>
    );
}
