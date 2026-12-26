import { ActionIcon, Button, Menu, Skeleton } from "@mantine/core";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconAdjustmentsHorizontal,
    IconArchive,
    IconArrowLeft,
    IconArrowRight,
    IconDots,
    IconEdit,
    IconPrinter,
    IconRestore,
    IconTrash,
} from "@tabler/icons-react";
import { useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";

import { AdjustmentFormDrawer } from "../components/AdjustmentFormDrawer";
import { AmsPrintFormDrawer } from "../components/AmsPrintFormDrawer";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { PrintFormDrawer } from "../components/PrintFormDrawer";
import { SpoolFormDrawer } from "../components/SpoolFormDrawer";
import { SpoolSwatch } from "../components/SpoolSwatch";
import { StatusText, type StatusTone } from "../components/StatusText";
import { StockMeter, type StockTone } from "../components/StockMeter";
import { db } from "../db";
import { useInventoryData } from "../hooks/useInventoryData";
import type {
    AdjustmentRecord,
    LedgerEntry,
    PrintRecord,
    Spool,
} from "../types";
import { getSpoolArchiveCopy } from "../utils/archiveCopy";
import {
    formatStockPercent,
    getEstimatedPrintCost,
    getLedgerEntries,
    getMaterialName,
    getPrintTotal,
    getProgressValue,
    getStockPercent,
} from "../utils/filament";
import {
    formatDate,
    formatDateTime,
    formatGrams,
    formatPrice,
} from "../utils/format";

export function FilamentDetailPage() {
    const { spoolId } = useParams();
    const navigate = useNavigate();
    const { spools, prints, adjustments, amsGroups, balanceBySpool, loading } =
        useInventoryData();
    const spool = spools.find(({ id }) => id === spoolId);
    const [editOpened, editModal] = useDisclosure(false);
    const [printOpened, printModal] = useDisclosure(false);
    const [amsOpened, amsModal] = useDisclosure(false);
    const [adjustmentOpened, adjustmentModal] = useDisclosure(false);
    const [editingPrint, setEditingPrint] = useState<PrintRecord>();
    const [editingAmsPrintId, setEditingAmsPrintId] = useState<string>();
    const [editingAdjustment, setEditingAdjustment] =
        useState<AdjustmentRecord>();

    if (loading) {
        return (
            <div className="page-stack detail-page" aria-busy="true">
                <Skeleton height={20} width={110} radius="sm" />
                <Skeleton height={42} width="42%" radius="sm" />
                <div className="detail-overview">
                    <Skeleton height={292} radius={12} />
                    <Skeleton height={292} radius={12} />
                </div>
                <Skeleton height={260} radius={12} />
            </div>
        );
    }

    if (!spool) {
        return (
            <div className="page-stack detail-page">
                <Link to="/filaments" className="back-link">
                    <IconArrowLeft size={16} aria-hidden="true" />
                    Filaments
                </Link>
                <EmptyState
                    title="Spool not found"
                    description="It may have been removed, or this link is invalid."
                    actionLabel="Back to filaments"
                    onAction={() => navigate("/filaments")}
                />
            </div>
        );
    }

    const spoolPrints = prints.filter((record) => record.spoolId === spool.id);
    const spoolAdjustments = adjustments.filter(
        (record) => record.spoolId === spool.id,
    );
    const entries = getLedgerEntries(spoolPrints, spoolAdjustments).reverse();
    const balance = balanceBySpool.get(spool.id) ?? spool.initialWeightG;
    const printedWeight = spoolPrints.reduce(
        (sum, record) => sum + getPrintTotal(record),
        0,
    );
    const estimatedCost =
        spool.purchasePrice === undefined
            ? undefined
            : spoolPrints.reduce(
                  (sum, record) =>
                      sum + (getEstimatedPrintCost(spool, record) ?? 0),
                  0,
              );
    const progress = getProgressValue(balance, spool.initialWeightG);
    const balancePercent = getStockPercent(balance, spool.initialWeightG);
    const percentLabel = formatStockPercent(balancePercent);
    const balanceParts = formatGrams(balance).split(" ");
    const unit = balanceParts.pop();
    const amount = balanceParts.join(" ");
    const isBelowZero = balance < 0;
    const isLow = !isBelowZero && progress < 20;
    const isArchived = Boolean(spool.archivedAt);
    const statusLabel = isArchived
        ? "Archived"
        : isBelowZero
          ? "Below zero"
          : isLow
            ? "Running low"
            : "In stock";
    const statusTone: StatusTone = isArchived
        ? "neutral"
        : isBelowZero
          ? "danger"
          : isLow
            ? "warning"
            : "positive";
    const meterTone: StockTone = isArchived
        ? "muted"
        : isBelowZero
          ? "danger"
          : isLow
            ? "warning"
            : "accent";

    const openPrint = (record?: PrintRecord) => {
        if (record?.amsPrintId) {
            setEditingAmsPrintId(record.amsPrintId);
            amsModal.open();
            return;
        }
        setEditingPrint(record);
        printModal.open();
    };

    const openAdjustment = (record?: AdjustmentRecord) => {
        setEditingAdjustment(record);
        adjustmentModal.open();
    };

    const toggleArchive = () => {
        const restoring = Boolean(spool.archivedAt);
        const copy = getSpoolArchiveCopy(spool.name, restoring);
        modals.openConfirmModal({
            title: copy.title,
            children: copy.message,
            labels: {
                confirm: copy.confirmLabel,
                cancel: copy.cancelLabel,
            },
            onConfirm: async () => {
                await db.spools.update(spool.id, {
                    archivedAt: restoring
                        ? undefined
                        : new Date().toISOString(),
                    updatedAt: new Date().toISOString(),
                });
                notifications.show({
                    color: "teal",
                    message: restoring ? "Spool restored." : "Spool archived.",
                });
            },
        });
    };

    const removeEntry = (entry: LedgerEntry) => {
        const label =
            entry.type === "print"
                ? entry.record.projectName
                : entry.record.reason;
        modals.openConfirmModal({
            title: "Delete this activity?",
            children: `“${label}” will be deleted and the balance recalculated.`,
            labels: { confirm: "Delete", cancel: "Cancel" },
            confirmProps: { color: "red" },
            onConfirm: async () => {
                if (entry.type === "print")
                    await db.prints.delete(entry.record.id);
                else await db.adjustments.delete(entry.record.id);
                notifications.show({
                    color: "teal",
                    message: "Entry deleted.",
                });
            },
        });
    };

    return (
        <div className="page-stack detail-page">
            <Link to="/filaments" className="back-link">
                <IconArrowLeft size={16} aria-hidden="true" />
                Filaments
            </Link>

            <PageHeader
                title={spool.name}
                description={
                    <span className="detail-meta">
                        {getMaterialName(spool)}
                        {spool.brand ? ` · ${spool.brand}` : ""}
                    </span>
                }
                actions={
                    <>
                        {!isArchived ? (
                            <>
                                <Button
                                    variant="default"
                                    leftSection={
                                        <IconAdjustmentsHorizontal size={17} />
                                    }
                                    onClick={() => openAdjustment()}
                                >
                                    Adjust stock
                                </Button>
                                <Button
                                    leftSection={<IconPrinter size={17} />}
                                    onClick={() => openPrint()}
                                >
                                    Log print
                                </Button>
                            </>
                        ) : null}
                        <Menu position="bottom-end" shadow="md" width={180}>
                            <Menu.Target>
                                <ActionIcon
                                    variant="default"
                                    size="lg"
                                    aria-label="More spool actions"
                                >
                                    <IconDots size={18} />
                                </ActionIcon>
                            </Menu.Target>
                            <Menu.Dropdown>
                                <Menu.Item
                                    leftSection={<IconEdit size={16} />}
                                    onClick={editModal.open}
                                >
                                    Edit spool
                                </Menu.Item>
                                <Menu.Item
                                    leftSection={
                                        isArchived ? (
                                            <IconRestore size={16} />
                                        ) : (
                                            <IconArchive size={16} />
                                        )
                                    }
                                    onClick={toggleArchive}
                                >
                                    {isArchived
                                        ? "Restore spool"
                                        : "Archive spool"}
                                </Menu.Item>
                            </Menu.Dropdown>
                        </Menu>
                    </>
                }
            />

            {isArchived ? (
                <div className="inline-notice" role="status">
                    <IconArchive size={18} aria-hidden="true" />
                    <p>
                        <strong>Archived spool</strong>
                        <span>Stock changes are disabled.</span>
                    </p>
                    <Button
                        size="xs"
                        variant="default"
                        leftSection={<IconRestore size={15} />}
                        onClick={toggleArchive}
                    >
                        Restore
                    </Button>
                </div>
            ) : null}

            <div className="detail-overview">
                <section
                    className={`panel stock-detail${isBelowZero ? " is-danger" : ""}`}
                    aria-label={`${spool.name} stock summary`}
                >
                    <div className="stock-detail-head">
                        <p className="stock-label">Remaining</p>
                        <StatusText tone={statusTone}>{statusLabel}</StatusText>
                    </div>
                    <div className="stock-figure stock-figure--detail">
                        <strong>{amount}</strong>
                        <span>{unit}</span>
                    </div>
                    <p className="detail-percent">
                        {percentLabel} of {formatGrams(spool.initialWeightG)}{" "}
                        starting weight
                    </p>
                    <StockMeter
                        className="detail-stock-meter"
                        value={progress}
                        tone={meterTone}
                        label={`${spool.name} remaining filament`}
                        valueText={`Recorded balance ${formatGrams(balance)}, ${percentLabel} of starting weight`}
                    />
                    <div className="detail-stats">
                        <div>
                            <span>Printed</span>
                            <strong>{formatGrams(printedWeight)}</strong>
                        </div>
                        <div>
                            <span>Estimated cost</span>
                            <strong>
                                {estimatedCost !== undefined
                                    ? formatPrice(estimatedCost)
                                    : "Not priced"}
                            </strong>
                        </div>
                        <div>
                            <span>Entries</span>
                            <strong>{entries.length}</strong>
                        </div>
                    </div>
                </section>

                <section
                    className="panel detail-facts"
                    aria-labelledby="filament-details-heading"
                >
                    <h2 id="filament-details-heading">Details</h2>
                    <dl className="fact-list">
                        <div className="fact-row">
                            <dt>Material</dt>
                            <dd>{getMaterialName(spool)}</dd>
                        </div>
                        <div className="fact-row">
                            <dt>Starting weight</dt>
                            <dd>{formatGrams(spool.initialWeightG)}</dd>
                        </div>
                        <div className="fact-row">
                            <dt>Purchase price</dt>
                            <dd>
                                <strong>
                                    {spool.purchasePrice !== undefined
                                        ? formatPrice(spool.purchasePrice)
                                        : "Not set"}
                                </strong>
                                {spool.purchasePrice !== undefined ? (
                                    <span>
                                        {formatPrice(
                                            spool.purchasePrice /
                                                spool.initialWeightG,
                                        )}{" "}
                                        per gram
                                    </span>
                                ) : null}
                            </dd>
                        </div>
                        <div className="fact-row">
                            <dt>Purchase date</dt>
                            <dd>
                                {spool.purchaseDate
                                    ? formatDate(spool.purchaseDate)
                                    : "Not set"}
                            </dd>
                        </div>
                        <div className="fact-row">
                            <dt>Color</dt>
                            <dd className="fact-color">
                                {spool.color ? (
                                    <>
                                        <SpoolSwatch
                                            size="small"
                                            color={spool.color}
                                        />
                                        <span>{spool.color}</span>
                                    </>
                                ) : (
                                    "Not set"
                                )}
                            </dd>
                        </div>
                    </dl>

                    {spool.notes ? (
                        <div className="fact-notes">
                            <h3>Notes</h3>
                            <p>{spool.notes}</p>
                        </div>
                    ) : null}
                </section>
            </div>

            <section
                className="detail-activity"
                aria-labelledby="spool-history-heading"
            >
                <div className="section-heading">
                    <h2 id="spool-history-heading">Activity</h2>
                    {entries.length ? (
                        <Link
                            className="text-link"
                            to={`/history?spool=${spool.id}`}
                        >
                            Full history
                            <IconArrowRight size={16} aria-hidden="true" />
                        </Link>
                    ) : null}
                </div>

                {entries.length ? (
                    <div className="panel panel--flush">
                        <ol className="activity-list">
                            {entries.map((entry) => (
                                <ActivityRow
                                    key={`${entry.type}-${entry.record.id}`}
                                    entry={entry}
                                    spool={spool}
                                    onEdit={() =>
                                        entry.type === "print"
                                            ? openPrint(entry.record)
                                            : openAdjustment(entry.record)
                                    }
                                    onDelete={() => removeEntry(entry)}
                                />
                            ))}
                        </ol>
                    </div>
                ) : (
                    <div className="empty-panel">
                        <p>No prints or stock changes yet.</p>
                        {!isArchived ? (
                            <Button
                                variant="default"
                                size="sm"
                                leftSection={<IconPrinter size={16} />}
                                onClick={() => openPrint()}
                            >
                                Log print
                            </Button>
                        ) : null}
                    </div>
                )}
            </section>

            <SpoolFormDrawer
                opened={editOpened}
                onClose={editModal.close}
                spool={spool}
            />
            <PrintFormDrawer
                opened={printOpened}
                onClose={printModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                record={editingPrint}
                initialSpoolId={spool.id}
                lockSpool
            />
            <AmsPrintFormDrawer
                opened={amsOpened}
                onClose={amsModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                amsGroups={amsGroups}
                amsPrintId={editingAmsPrintId}
            />
            <AdjustmentFormDrawer
                opened={adjustmentOpened}
                onClose={adjustmentModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                record={editingAdjustment}
                initialSpoolId={spool.id}
                lockSpool
            />
        </div>
    );
}

function ActivityRow({
    entry,
    spool,
    onEdit,
    onDelete,
}: {
    entry: LedgerEntry;
    spool: Spool;
    onEdit: () => void;
    onDelete: () => void;
}) {
    const isPrint = entry.type === "print";
    const print = isPrint ? entry.record : undefined;
    const adjustment = !isPrint ? entry.record : undefined;
    const printCost = print ? getEstimatedPrintCost(spool, print) : undefined;
    const title = print ? print.projectName : (adjustment?.reason ?? "");
    const detail = print
        ? `${print.amsPrintId ? "AMS · " : ""}${print.quantity} × ${formatGrams(print.gramsPerItem)}${
              printCost !== undefined ? ` · ${formatPrice(printCost)}` : ""
          }`
        : adjustment?.kind === "set"
          ? "Measured remaining weight"
          : adjustment?.kind === "add"
            ? "Added to stock"
            : "Removed from stock";
    const change = print
        ? `−${formatGrams(getPrintTotal(print))}`
        : adjustment?.kind === "set"
          ? `Set ${formatGrams(adjustment.amountG)}`
          : `${adjustment?.kind === "add" ? "+" : "−"}${formatGrams(adjustment?.amountG ?? 0)}`;
    const positive = adjustment?.kind === "add";
    const neutral = adjustment?.kind === "set";

    return (
        <li className="activity-item">
            <span
                className={`activity-icon${isPrint ? " is-print" : ""}`}
                aria-hidden="true"
            >
                {isPrint ? (
                    <IconPrinter size={17} />
                ) : (
                    <IconAdjustmentsHorizontal size={17} />
                )}
            </span>
            <div className="activity-copy">
                <h3>{title}</h3>
                <p>
                    {detail} ·{" "}
                    <time dateTime={entry.occurredAt}>
                        {formatDateTime(entry.occurredAt)}
                    </time>
                </p>
            </div>
            <strong
                className={`activity-change${positive ? " is-positive" : ""}${neutral ? " is-neutral" : ""}`}
            >
                {change}
            </strong>
            <Menu position="bottom-end" shadow="md" width={160}>
                <Menu.Target>
                    <ActionIcon
                        variant="subtle"
                        color="gray"
                        size="md"
                        aria-label={`Actions for ${title}`}
                    >
                        <IconDots size={18} />
                    </ActionIcon>
                </Menu.Target>
                <Menu.Dropdown>
                    <Menu.Item
                        leftSection={<IconEdit size={15} />}
                        onClick={onEdit}
                    >
                        Edit
                    </Menu.Item>
                    <Menu.Item
                        color="red"
                        leftSection={<IconTrash size={15} />}
                        onClick={onDelete}
                    >
                        Delete
                    </Menu.Item>
                </Menu.Dropdown>
            </Menu>
        </li>
    );
}
