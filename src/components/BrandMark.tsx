interface BrandMarkProps {
    size?: "small" | "default";
}

export function BrandMark({ size = "default" }: BrandMarkProps) {
    return (
        <span
            className={`brand-mark${size === "small" ? " brand-mark--small" : ""}`}
            aria-hidden="true"
        >
            <svg viewBox="0 0 32 32" fill="none">
                <path d="M8 5.5h16v4H8zM8 22.5h16v4H8z" fill="currentColor" />
                <rect
                    x="10"
                    y="9.5"
                    width="12"
                    height="13"
                    rx="2"
                    stroke="currentColor"
                    strokeWidth="2"
                />
                <path
                    d="M11 12.7h10M11 16h10M11 19.3h10"
                    stroke="currentColor"
                    strokeWidth="1.7"
                    strokeLinecap="round"
                />
            </svg>
        </span>
    );
}
