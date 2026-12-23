import type { ReactNode } from "react";

export type StatusTone = "neutral" | "positive" | "warning" | "danger";

export function StatusText({
    tone,
    children,
}: {
    tone: StatusTone;
    children: ReactNode;
}) {
    return (
        <span className={`status-text status-text--${tone}`}>
            <span className="status-dot" aria-hidden="true" />
            {children}
        </span>
    );
}
