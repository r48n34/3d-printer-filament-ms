import { Button } from "@mantine/core";
import { IconDisc } from "@tabler/icons-react";

interface EmptyStateProps {
    title: string;
    description: string;
    actionLabel?: string;
    onAction?: () => void;
}

export function EmptyState({
    title,
    description,
    actionLabel,
    onAction,
}: EmptyStateProps) {
    return (
        <div className="empty-state">
            <span className="empty-state-mark" aria-hidden="true">
                <IconDisc size={22} stroke={1.7} />
            </span>
            <h2>{title}</h2>
            <p>{description}</p>
            {actionLabel && onAction ? (
                <Button mt="sm" onClick={onAction}>
                    {actionLabel}
                </Button>
            ) : null}
        </div>
    );
}
