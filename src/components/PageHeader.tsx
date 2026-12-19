import type { ReactNode } from "react";

interface PageHeaderProps {
    title: string;
    description: string;
    actions?: ReactNode;
}

export function PageHeader({ title, description, actions }: PageHeaderProps) {
    return (
        <header className="page-header">
            <div className="page-heading">
                <h1 className="page-title">{title}</h1>
                <p className="page-description">{description}</p>
            </div>
            {actions ? (
                <div className="page-header-actions">{actions}</div>
            ) : null}
        </header>
    );
}
