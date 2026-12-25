import { useId } from "react";

interface BrandMarkProps {
    size?: "small" | "default";
}

export function BrandMark({ size = "default" }: BrandMarkProps) {
    const id = useId();
    const topId = `${id}-top`;
    const botId = `${id}-bot`;
    const coreId = `${id}-core`;
    const cardId = `${id}-card`;

    return (
        <span
            className={`brand-mark${size === "small" ? " brand-mark--small" : ""}`}
            aria-hidden="true"
        >
            <svg viewBox="20 18 68 72" fill="none">
                <defs>
                    <linearGradient
                        id={topId}
                        x1="28"
                        y1="24"
                        x2="80"
                        y2="48"
                        gradientUnits="userSpaceOnUse"
                    >
                        <stop offset="0" stopColor="#FFFFFF" />
                        <stop offset="0.6" stopColor="#DCEBFF" />
                        <stop offset="1" stopColor="#9FC1F2" />
                    </linearGradient>
                    <linearGradient
                        id={botId}
                        x1="28"
                        y1="62"
                        x2="80"
                        y2="86"
                        gradientUnits="userSpaceOnUse"
                    >
                        <stop offset="0" stopColor="#6A9BE8" />
                        <stop offset="0.5" stopColor="#3C70D8" />
                        <stop offset="1" stopColor="#234CB0" />
                    </linearGradient>
                    <linearGradient
                        id={coreId}
                        x1="34"
                        y1="40"
                        x2="74"
                        y2="68"
                        gradientUnits="userSpaceOnUse"
                    >
                        <stop offset="0" stopColor="#3B72EA" />
                        <stop offset="0.5" stopColor="#5B95FF" />
                        <stop offset="1" stopColor="#30D1A9" />
                    </linearGradient>
                    <linearGradient
                        id={cardId}
                        x1="0"
                        y1="0"
                        x2="23"
                        y2="25"
                        gradientUnits="userSpaceOnUse"
                    >
                        <stop offset="0" stopColor="#F6FAFF" />
                        <stop offset="1" stopColor="#D2E3FA" />
                    </linearGradient>
                </defs>
                <ellipse
                    cx="52"
                    cy="83"
                    rx="26"
                    ry="7"
                    fill="#040A12"
                    fillOpacity="0.48"
                />
                <path
                    d="M26,64.5v4.2c0,7 11.6,12.6 26,12.6s26,-5.6 26,-12.6v-4.2z"
                    fill="#1B3A8A"
                />
                <ellipse cx="52" cy="64.5" rx="26" ry="12.6" fill={`url(#${botId})`} />
                <path
                    d="M32,37v26c0,5.2 9,9.5 20,9.5s20,-4.3 20,-9.5v-26z"
                    fill={`url(#${coreId})`}
                />
                <path
                    d="M32.4,44.5c0,5.1 8.8,9.2 19.6,9.2s19.6,-4.1 19.6,-9.2"
                    stroke="#DCEBFF"
                    strokeOpacity="0.42"
                    strokeWidth="1.6"
                />
                <path
                    d="M32.4,57.1c0,5.1 8.8,9.2 19.6,9.2s19.6,-4.1 19.6,-9.2"
                    stroke="#A7F5DF"
                    strokeOpacity="0.65"
                    strokeWidth="1.8"
                />
                <path
                    d="M26,35.5v3.8c0,7 11.6,12.6 26,12.6s26,-5.6 26,-12.6v-3.8z"
                    fill="#9BBCEF"
                />
                <ellipse cx="52" cy="35.5" rx="26" ry="12.6" fill={`url(#${topId})`} />
                <ellipse cx="52" cy="35.5" rx="9.2" ry="4.5" fill="#183268" />
                <ellipse cx="52" cy="36.2" rx="6.2" ry="3.0" fill="#0D1D3D" />
                <ellipse
                    cx="52"
                    cy="35.5"
                    rx="18.2"
                    ry="8.7"
                    stroke="#2A58C7"
                    strokeOpacity="0.22"
                    strokeWidth="1.1"
                />
                <g transform="translate(59, 53)">
                    <rect
                        width="23"
                        height="25"
                        rx="5.5"
                        fill={`url(#${cardId})`}
                        stroke="#FFFFFF"
                        strokeWidth="0.9"
                    />
                    <rect x="4.5" y="6" width="14" height="2.6" rx="1.3" fill="#2556D8" />
                    <rect x="4.5" y="11.2" width="10" height="2.4" rx="1.2" fill="#638CE8" />
                    <rect
                        x="4.5"
                        y="16.4"
                        width="12.5"
                        height="2.4"
                        rx="1.2"
                        fill="#28A988"
                    />
                </g>
            </svg>
        </span>
    );
}
