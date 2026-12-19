import { ActionIcon, Menu, Tooltip } from "@mantine/core";
import {
    IconArchive,
    IconArrowUpRight,
    IconDots,
    IconEdit,
    IconRestore,
} from "@tabler/icons-react";
import type { KeyboardEvent, MouseEvent as ReactMouseEvent } from "react";

import type { Spool } from "../types";
import {
    formatStockPercent,
    getMaterialName,
    getProgressValue,
    getStockPercent,
} from "../utils/filament";
import { formatGrams } from "../utils/format";

interface SpoolCardProps {
    spool: Spool;
    balance: number;
    onEdit: () => void;
    onArchive: () => void;
    onOpen?: () => void;
}

function getBalanceStatus(balance: number, progress: number) {
    if (balance < 0)
        return {
            label: "Below zero",
            tone: "danger",
        };
    if (progress < 20)
        return {
            label: "Running low",
            tone: "warning",
        };
    return { label: "In stock", tone: "healthy" };
}

export function SpoolCard({
    spool,
    balance,
    onEdit,
    onArchive,
    onOpen,
}: SpoolCardProps) {
    const progress = getProgressValue(balance, spool.initialWeightG);
    const balancePercent = getStockPercent(balance, spool.initialWeightG);
    const percentLabel = formatStockPercent(balancePercent);
    const isAboveStart = balance > spool.initialWeightG;
    const status = getBalanceStatus(balance, progress);
    const balanceParts = formatGrams(balance).split(" ");
    const unit = balanceParts.pop();
    const amount = balanceParts.join(" ");
    const meta = [getMaterialName(spool), spool.brand]
        .filter(Boolean)
        .join(" · ");

    return (
        <article
            className={`spool-card${onOpen ? " spool-card--interactive" : ""}`}
            role={onOpen ? "link" : undefined}
            tabIndex={onOpen ? 0 : undefined}
            aria-label={onOpen ? `View details for ${spool.name}` : undefined}
            onClick={(event: ReactMouseEvent<HTMLElement>) => {
                if (!onOpen) return;
                if (
                    (event.target as HTMLElement).closest(
                        "button, a, [role='menuitem']",
                    )
                )
                    return;
                onOpen();
            }}
            onKeyDown={(event: KeyboardEvent<HTMLElement>) => {
                if (!onOpen || event.target !== event.currentTarget) return;
                if (event.key === "Enter" || event.key === " ") {
                    event.preventDefault();
                    onOpen();
                }
            }}
        >
            <div className="spool-card-head">
                <div className="spool-identity">
                    <span
                        className="spool-color"
                        style={{ backgroundColor: spool.color ?? "#b9c8b8" }}
                        aria-hidden="true"
                    />
                    <div className="spool-identity-copy">
                        <h3>{spool.name}</h3>
                        <p>{meta}</p>
                    </div>
                </div>
                <Menu position="bottom-end" shadow="md" width={190}>
                    <Menu.Target>
                        <Tooltip label="Spool actions">
                            <ActionIcon
                                variant="subtle"
                                color="gray"
                                className="card-menu-button"
                                aria-label={`Actions for ${spool.name}`}
                            >
                                <IconDots size={19} />
                            </ActionIcon>
                        </Tooltip>
                    </Menu.Target>
                    <Menu.Dropdown>
                        <Menu.Item
                            leftSection={<IconEdit size={16} />}
                            onClick={(event) => {
                                event.stopPropagation();
                                onEdit();
                            }}
                        >
                            Edit spool
                        </Menu.Item>
                        <Menu.Item
                            leftSection={
                                spool.archivedAt ? (
                                    <IconRestore size={16} />
                                ) : (
                                    <IconArchive size={16} />
                                )
                            }
                            onClick={(event) => {
                                event.stopPropagation();
                                onArchive();
                            }}
                        >
                            {spool.archivedAt
                                ? "Restore spool"
                                : "Archive spool"}
                        </Menu.Item>
                    </Menu.Dropdown>
                </Menu>
            </div>

            <div className="spool-card-body">
                <div className="spool-balance">
                    <span className="balance-label">Remaining</span>
                    <div className="balance-value">
                        <strong>{amount}</strong>
                        <span>{unit}</span>
                    </div>
                    <span className="balance-caption">
                        of {formatGrams(spool.initialWeightG)} at the start
                    </span>
                </div>
                <div
                    className={`spool-meter spool-meter--${status.tone}`}
                    role="progressbar"
                    aria-label={`${spool.name} remaining filament`}
                    aria-valuemin={0}
                    aria-valuemax={100}
                    aria-valuenow={Math.round(progress)}
                    aria-valuetext={`Recorded balance ${formatGrams(balance)}, ${percentLabel} of starting weight`}
                >
                    <div className="spool-meter-copy">
                        <strong>{percentLabel}</strong>
                        <span>
                            {isAboveStart || balance < 0 ? "of start" : "left"}
                        </span>
                    </div>
                    <div className="spool-meter-track" aria-hidden="true">
                        {progress > 0 ? (
                            <span
                                className="spool-meter-fill"
                                style={{ width: `${progress}%` }}
                            />
                        ) : null}
                    </div>
                </div>
            </div>

            <div className="spool-card-foot">
                <span className={`stock-status stock-status--${status.tone}`}>
                    <span aria-hidden="true" />
                    {spool.archivedAt ? "Archived spool" : status.label}
                </span>
                {onOpen ? (
                    <span className="spool-open">
                        Open spool <IconArrowUpRight size={15} />
                    </span>
                ) : null}
            </div>
        </article>
    );
}
