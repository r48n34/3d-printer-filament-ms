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
                <circle
                    cx="15.5"
                    cy="16.5"
                    r="10.25"
                    stroke="currentColor"
                    strokeWidth="4.8"
                />
                <circle cx="15.5" cy="16.5" r="3.3" fill="currentColor" />
                <path
                    d="M23.4 6.2 27.5 10.3"
                    stroke="currentColor"
                    strokeWidth="3.4"
                    strokeLinecap="round"
                />
            </svg>
        </span>
    );
}
