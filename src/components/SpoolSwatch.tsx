export function SpoolSwatch({
    color,
    size = "default",
}: {
    color?: string;
    size?: "small" | "default";
}) {
    return (
        <span
            className={`spool-swatch spool-swatch--${size}`}
            style={{ backgroundColor: color ?? "#c3ccd8" }}
            aria-hidden="true"
        />
    );
}
