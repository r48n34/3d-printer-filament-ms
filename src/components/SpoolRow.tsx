import { ActionIcon, Menu } from "@mantine/core";
import {
    IconArchive,
    IconDots,
    IconEdit,
    IconRestore,
} from "@tabler/icons-react";
import { Link } from "react-router-dom";

import type { Spool } from "../types";
import {
    formatStockPercent,
    getMaterialName,
    getProgressValue,
    getStockPercent,
} from "../utils/filament";
import { formatGrams } from "../utils/format";
import { SpoolSwatch } from "./SpoolSwatch";
import { StatusText, type StatusTone } from "./StatusText";
import { StockMeter, type StockTone } from "./StockMeter";

interface SpoolRowProps {
    spool: Spool;
    balance: number;
    onEdit: () => void;
    onArchive: () => void;
}

function getSpoolStatus(
    spool: Spool,
    balance: number,
    progress: number,
): { label: string; tone: StatusTone; meterTone: StockTone } {
    if (spool.archivedAt) {
        return { label: "Archived", tone: "neutral", meterTone: "muted" };
    }
    if (balance < 0) {
        return { label: "Below zero", tone: "danger", meterTone: "danger" };
    }
    if (progress < 20) {
        return { label: "Running low", tone: "warning", meterTone: "warning" };
    }
    return { label: "In stock", tone: "positive", meterTone: "accent" };
}

export function SpoolRow({ spool, balance, onEdit, onArchive }: SpoolRowProps) {
    const progress = getProgressValue(balance, spool.initialWeightG);
    const percent = formatStockPercent(
        getStockPercent(balance, spool.initialWeightG),
    );
    const status = getSpoolStatus(spool, balance, progress);
    const meta = [getMaterialName(spool), spool.brand]
        .filter(Boolean)
        .join(" · ");

    return (
        <tr className="spool-row">
            <td className="spool-cell-main">
                <div className="spool-identity">
                    <SpoolSwatch color={spool.color} />
                    <div className="spool-identity-copy">
                        <Link
                            to={`/filaments/${spool.id}`}
                            className="spool-link"
                            aria-label={`View details for ${spool.name}`}
                        >
                            {spool.name}
                        </Link>
                        {meta ? <p>{meta}</p> : null}
                    </div>
                </div>
            </td>
            <td className="spool-cell-remaining" data-label="Remaining">
                <div className="remaining-line">
                    <strong>{formatGrams(balance)}</strong>
                    <span>{percent}</span>
                </div>
                <StockMeter
                    value={progress}
                    tone={status.meterTone}
                    label={`${spool.name} remaining filament`}
                    valueText={`Recorded balance ${formatGrams(balance)}, ${percent} of starting weight`}
                />
            </td>
            <td className="spool-cell-status" data-label="Status">
                <StatusText tone={status.tone}>{status.label}</StatusText>
            </td>
            <td className="spool-cell-actions">
                <Menu position="bottom-end" shadow="md" width={180}>
                    <Menu.Target>
                        <ActionIcon
                            variant="subtle"
                            color="gray"
                            size="md"
                            aria-label={`Actions for ${spool.name}`}
                        >
                            <IconDots size={18} />
                        </ActionIcon>
                    </Menu.Target>
                    <Menu.Dropdown>
                        <Menu.Item
                            leftSection={<IconEdit size={16} />}
                            onClick={onEdit}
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
                            onClick={onArchive}
                        >
                            {spool.archivedAt
                                ? "Restore spool"
                                : "Archive spool"}
                        </Menu.Item>
                    </Menu.Dropdown>
                </Menu>
            </td>
        </tr>
    );
}
