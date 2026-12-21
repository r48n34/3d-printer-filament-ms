import {
    ActionIcon,
    Button,
    Menu,
    Select,
    TextInput,
    Tooltip,
} from "@mantine/core";
import { DatePickerInput } from "@mantine/dates";
import { useDisclosure } from "@mantine/hooks";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconAdjustmentsHorizontal,
    IconDots,
    IconEdit,
    IconPrinter,
    IconSearch,
    IconTrash,
    IconX,
} from "@tabler/icons-react";
import dayjs from "dayjs";
import { useState } from "react";
import { useSearchParams } from "react-router-dom";

import { AdjustmentFormModal } from "../components/AdjustmentFormModal";
import { EmptyState } from "../components/EmptyState";
import { PageHeader } from "../components/PageHeader";
import { PrintFormModal } from "../components/PrintFormModal";
import { db } from "../db";
import { useInventoryData } from "../hooks/useInventoryData";
import type {
    AdjustmentRecord,
    LedgerEntry,
    PrintRecord,
    Spool,
} from "../types";
import {
    getEstimatedPrintCost,
    getLedgerEntries,
    getPrintTotal,
} from "../utils/filament";
import { formatDateTime, formatGrams, formatMoney } from "../utils/format";

export function HistoryPage() {
    const { spools, prints, adjustments } = useInventoryData();
    const [printOpened, printModal] = useDisclosure(false);
    const [adjustmentOpened, adjustmentModal] = useDisclosure(false);
    const [editingPrint, setEditingPrint] = useState<PrintRecord>();
    const [editingAdjustment, setEditingAdjustment] =
        useState<AdjustmentRecord>();
    const [searchParams] = useSearchParams();
    const [type, setType] = useState<string | null>(null);
    const [spoolId, setSpoolId] = useState<string | null>(
        searchParams.get("spool"),
    );
    const [search, setSearch] = useState("");
    const [dateRange, setDateRange] = useState<[string | null, string | null]>([
        null,
        null,
    ]);

    const allEntries = getLedgerEntries(prints, adjustments).reverse();
    const entries = allEntries.filter((entry) => {
        if (type && entry.type !== type) return false;
        if (spoolId && entry.record.spoolId !== spoolId) return false;
        if (
            dateRange[0] &&
            dayjs(entry.occurredAt).isBefore(dayjs(dateRange[0]).startOf("day"))
        )
            return false;
        if (
            dateRange[1] &&
            dayjs(entry.occurredAt).isAfter(dayjs(dateRange[1]).endOf("day"))
        )
            return false;
        const term = search.trim().toLowerCase();
        if (!term) return true;
        const text =
            entry.type === "print"
                ? entry.record.projectName
                : entry.record.reason;
        return text.toLowerCase().includes(term);
    });
    const hasActiveFilters = Boolean(
        search || type || spoolId || dateRange[0] || dateRange[1],
    );
    const hasAnyActivity = allEntries.length > 0;

    const openPrint = (record?: PrintRecord) => {
        setEditingPrint(record);
        printModal.open();
    };

    const openAdjustment = (record?: AdjustmentRecord) => {
        setEditingAdjustment(record);
        adjustmentModal.open();
    };

    const clearFilters = () => {
        setSearch("");
        setType(null);
        setSpoolId(null);
        setDateRange([null, null]);
    };

    const remove = (entry: LedgerEntry) => {
        const label =
            entry.type === "print"
                ? entry.record.projectName
                : entry.record.reason;
        modals.openConfirmModal({
            title: "Delete this history entry?",
            children: `“${label}” will be permanently removed and the spool balance will be recalculated.`,
            labels: { confirm: "Delete entry", cancel: "Cancel" },
            confirmProps: { color: "red" },
            onConfirm: async () => {
                if (entry.type === "print")
                    await db.prints.delete(entry.record.id);
                else await db.adjustments.delete(entry.record.id);
                notifications.show({
                    color: "teal",
                    message: "History entry deleted.",
                });
            },
        });
    };

    return (
        <div className="history-page">
            <PageHeader
                title="Activity history"
                description="Review, add, and correct filament prints and stock adjustments."
                actions={
                    <>
                        <Button
                            variant="default"
                            leftSection={
                                <IconAdjustmentsHorizontal size={17} />
                            }
                            onClick={() => openAdjustment()}
                            disabled={
                                !spools.some(({ archivedAt }) => !archivedAt)
                            }
                        >
                            Adjust stock
                        </Button>
                        <Button
                            leftSection={<IconPrinter size={17} />}
                            onClick={() => openPrint()}
                            disabled={
                                !spools.some(({ archivedAt }) => !archivedAt)
                            }
                        >
                            Add print
                        </Button>
                    </>
                }
            />

            <div
                className="history-filters"
                role="search"
                aria-label="Filter history"
            >
                <TextInput
                    className="history-filter-search"
                    label="Search history"
                    placeholder="Project or adjustment reason"
                    leftSection={<IconSearch size={16} />}
                    value={search}
                    onChange={(event) => setSearch(event.currentTarget.value)}
                />
                <Select
                    className="history-filter-type"
                    label="Entry type"
                    placeholder="All activity"
                    clearable
                    data={[
                        { value: "print", label: "Prints" },
                        { value: "adjustment", label: "Adjustments" },
                    ]}
                    value={type}
                    onChange={setType}
                />
                <Select
                    className="history-filter-spool"
                    label="Spool"
                    placeholder="All spools"
                    clearable
                    searchable
                    data={spools.map((spool) => ({
                        value: spool.id,
                        label: spool.name,
                    }))}
                    value={spoolId}
                    onChange={setSpoolId}
                />
                <DatePickerInput
                    className="history-filter-date"
                    type="range"
                    label="Date range"
                    placeholder="Any dates"
                    clearable
                    value={dateRange}
                    onChange={setDateRange}
                />
            </div>

            {hasAnyActivity ? (
                <div className="history-summary">
                    <p>
                        {hasActiveFilters ? (
                            <>
                                Showing <strong>{entries.length}</strong> of{" "}
                                {allEntries.length} entries
                            </>
                        ) : (
                            <>
                                <strong>{entries.length}</strong>{" "}
                                {entries.length === 1 ? "entry" : "entries"} in
                                your ledger
                            </>
                        )}
                    </p>
                    {hasActiveFilters ? (
                        <button
                            type="button"
                            className="text-button"
                            onClick={clearFilters}
                        >
                            Clear filters
                            <IconX size={14} aria-hidden="true" />
                        </button>
                    ) : null}
                </div>
            ) : null}

            {entries.length ? (
                <section
                    className="history-ledger"
                    aria-label="Activity ledger"
                >
                    <div className="history-table-head" aria-hidden="true">
                        <span />
                        <span>Activity</span>
                        <span>Spool</span>
                        <span>Date</span>
                        <span>Change</span>
                        <span>Est. material cost</span>
                        <span />
                    </div>
                    <ol className="history-list">
                        {entries.map((entry) => (
                            <HistoryRow
                                key={`${entry.type}-${entry.record.id}`}
                                entry={entry}
                                spool={spools.find(
                                    ({ id }) => id === entry.record.spoolId,
                                )}
                                onEdit={() =>
                                    entry.type === "print"
                                        ? openPrint(entry.record)
                                        : openAdjustment(entry.record)
                                }
                                onDelete={() => remove(entry)}
                            />
                        ))}
                    </ol>
                </section>
            ) : (
                <EmptyState
                    title={
                        hasAnyActivity
                            ? "No matching activity"
                            : "No history yet"
                    }
                    description={
                        hasAnyActivity
                            ? "Try changing the filters."
                            : spools.length
                              ? spools.some(({ archivedAt }) => !archivedAt)
                                  ? "Record a print or stock adjustment to begin your ledger."
                                  : "Restore a spool or add a new one to start recording activity."
                              : "Add a filament spool before recording prints or adjustments."
                    }
                />
            )}

            <PrintFormModal
                opened={printOpened}
                onClose={printModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                record={editingPrint}
            />
            <AdjustmentFormModal
                opened={adjustmentOpened}
                onClose={adjustmentModal.close}
                spools={spools}
                prints={prints}
                adjustments={adjustments}
                record={editingAdjustment}
            />
        </div>
    );
}

function entryDetails(entry: LedgerEntry) {
    if (entry.type === "print") {
        return {
            title: entry.record.projectName,
            detail: `${entry.record.quantity} × ${formatGrams(entry.record.gramsPerItem)}`,
            change: `−${formatGrams(getPrintTotal(entry.record))}`,
            tone: "print",
            badge: "Print",
        };
    }
    const change =
        entry.record.kind === "add"
            ? `+${formatGrams(entry.record.amountG)}`
            : entry.record.kind === "remove"
              ? `−${formatGrams(entry.record.amountG)}`
              : `Set to ${formatGrams(entry.record.amountG)}`;
    return {
        title: entry.record.reason,
        detail:
            entry.record.kind === "set"
                ? "Actual weight set"
                : `${
                      entry.record.kind === "add"
                          ? "Added to stock"
                          : "Removed from stock"
                  }`,
        change,
        tone: entry.record.kind,
        badge: "Adjustment",
    };
}

function EntryMenu({
    entry,
    onEdit,
    onDelete,
}: {
    entry: LedgerEntry;
    onEdit: () => void;
    onDelete: () => void;
}) {
    return (
        <div className="history-entry-menu">
            <Menu position="bottom-end" shadow="md" width={160}>
                <Menu.Target>
                    <Tooltip label="Entry actions">
                        <ActionIcon
                            variant="subtle"
                            color="gray"
                            className="history-menu-button"
                            aria-label={`Actions for ${entry.type} entry`}
                        >
                            <IconDots size={18} />
                        </ActionIcon>
                    </Tooltip>
                </Menu.Target>
                <Menu.Dropdown>
                    <Menu.Item
                        leftSection={<IconEdit size={16} />}
                        onClick={onEdit}
                    >
                        Edit
                    </Menu.Item>
                    <Menu.Item
                        color="red"
                        leftSection={<IconTrash size={16} />}
                        onClick={onDelete}
                    >
                        Delete
                    </Menu.Item>
                </Menu.Dropdown>
            </Menu>
        </div>
    );
}

function HistoryRow({
    entry,
    spool,
    onEdit,
    onDelete,
}: {
    entry: LedgerEntry;
    spool?: Spool;
    onEdit: () => void;
    onDelete: () => void;
}) {
    const details = entryDetails(entry);
    const isPrint = entry.type === "print";
    const estimatedCost =
        isPrint && spool
            ? getEstimatedPrintCost(spool, entry.record)
            : undefined;
    const costLabel = isPrint
        ? estimatedCost !== undefined
            ? formatMoney(estimatedCost, spool?.purchaseCurrency)
            : "Not priced"
        : "—";

    return (
        <li className="history-row">
            <div className="history-primary">
                <span
                    className={`history-type-icon history-type-icon--${details.tone}`}
                    aria-hidden="true"
                >
                    {isPrint ? (
                        <IconPrinter size={18} />
                    ) : (
                        <IconAdjustmentsHorizontal size={18} />
                    )}
                </span>
                <div className="history-main">
                    <div className="history-title-line">
                        <h3>{details.title}</h3>
                        <span
                            className={`history-kind history-kind--${details.tone}`}
                        >
                            {details.badge}
                        </span>
                    </div>
                    <p>{details.detail}</p>
                </div>
                <EntryMenu entry={entry} onEdit={onEdit} onDelete={onDelete} />
            </div>
            <div className="history-meta">
                <div className="history-spool">
                    {spool?.color ? (
                        <span
                            className="history-spool-dot"
                            style={{ backgroundColor: spool.color }}
                            aria-hidden="true"
                        />
                    ) : null}
                    <span>{spool?.name ?? "Missing spool"}</span>
                </div>
                <time dateTime={entry.occurredAt}>
                    {formatDateTime(entry.occurredAt)}
                </time>
            </div>
            <div className="history-values">
                <div className="history-change">
                    <span className="history-field-label">Change</span>
                    <strong>{details.change}</strong>
                </div>
                <div className="history-cost">
                    <span className="history-field-label">
                        Est. material cost
                    </span>
                    <strong
                        className={
                            isPrint && estimatedCost === undefined
                                ? "is-muted"
                                : undefined
                        }
                    >
                        {costLabel}
                    </strong>
                </div>
            </div>
        </li>
    );
}
