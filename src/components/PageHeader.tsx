import type { ReactNode } from "react";

interface PageHeaderProps {
    title: string;
    description?: ReactNode;
    actions?: ReactNode;
}

export function PageHeader({ title, description, actions }: PageHeaderProps) {
    return (
        <header className="page-header">
            <div className="page-heading">
                <h1 className="page-title">{title}</h1>
                {description ? (
                    <div className="page-description">{description}</div>
                ) : null}
            </div>
            {actions ? (
                <div className="page-header-actions">{actions}</div>
            ) : null}
        </header>
    );
}
