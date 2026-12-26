import {
    ActionIcon,
    Alert,
    Button,
    Drawer,
    NumberInput,
    Select,
    Text,
    Textarea,
    TextInput,
} from "@mantine/core";
import { DateTimePicker } from "@mantine/dates";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconAlertTriangle,
    IconChevronDown,
    IconPlus,
    IconX,
} from "@tabler/icons-react";
import dayjs from "dayjs";
import { useEffect, useState } from "react";

import { saveAmsPrint } from "../services/printRecords";
import type { AdjustmentRecord, AmsGroup, PrintRecord, Spool } from "../types";
import {
    calculateBalance,
    getEstimatedPrintCost,
    getPrintTotal,
} from "../utils/filament";
import { dateTimeInputValue, formatGrams, formatPrice } from "../utils/format";
import { SpoolSwatch } from "./SpoolSwatch";

interface AmsSpoolRow {
    recordId?: string;
    spoolId: string;
    gramsPerItem: number | string;
}

interface AmsPrintFormDrawerProps {
    opened: boolean;
    onClose: () => void;
    spools: Spool[];
    prints: PrintRecord[];
    adjustments: AdjustmentRecord[];
    amsGroups: AmsGroup[];
    amsPrintId?: string;
    initialGroupId?: string;
}

export function AmsPrintFormDrawer({
    opened,
    onClose,
    spools,
    prints,
    adjustments,
    amsGroups,
    amsPrintId,
    initialGroupId,
}: AmsPrintFormDrawerProps) {
    const editing = Boolean(amsPrintId);
    const [projectName, setProjectName] = useState("");
    const [quantity, setQuantity] = useState<number | string>(1);
    const [printedAt, setPrintedAt] = useState(dateTimeInputValue());
    const [notes, setNotes] = useState("");
    const [selectedGroupId, setSelectedGroupId] = useState<string | null>(null);
    const [rows, setRows] = useState<AmsSpoolRow[]>([]);
    const [addingSpoolId, setAddingSpoolId] = useState<string | null>(null);
    const [optionsOpen, setOptionsOpen] = useState(false);
    const [error, setError] = useState<string | null>(null);

    const spoolsById = new Map(spools.map((spool) => [spool.id, spool]));
    const groupsById = new Map(amsGroups.map((group) => [group.id, group]));

    useEffect(() => {
        if (!opened) return;
        setError(null);
        setAddingSpoolId(null);

        if (amsPrintId) {
            const existing = prints.filter(
                (record) => record.amsPrintId === amsPrintId,
            );
            const first = existing[0];
            setProjectName(first?.projectName ?? "");
            setQuantity(first?.quantity ?? 1);
            setPrintedAt(dateTimeInputValue(first?.printedAt));
            setNotes(first?.notes ?? "");
            setSelectedGroupId(null);
            setRows(
                existing.map((record) => ({
                    recordId: record.id,
                    spoolId: record.spoolId,
                    gramsPerItem: record.gramsPerItem,
                })),
            );
            setOptionsOpen(Boolean(first?.notes));
            return;
        }

        const group = initialGroupId
            ? groupsById.get(initialGroupId)
            : undefined;
        setProjectName("");
        setQuantity(1);
        setPrintedAt(dateTimeInputValue());
        setNotes("");
        setSelectedGroupId(group?.id ?? null);
        setOptionsOpen(false);
        setRows(
            group
                ? group.spoolIds
                      .filter((id) => {
                          const spool = spoolsById.get(id);
                          return Boolean(spool && !spool.archivedAt);
                      })
                      .map((id) => ({ spoolId: id, gramsPerItem: "" }))
                : [],
        );
        // Reset only when drawer opens or target changes.
        // oxlint-disable-next-line react-hooks/exhaustive-deps
    }, [opened, amsPrintId, initialGroupId]);

    const applyGroup = (groupId: string | null) => {
        setSelectedGroupId(groupId);
        if (!groupId) return;
        const group = groupsById.get(groupId);
        if (!group) return;
        const existingWeights = new Map(
            rows.map((row) => [row.spoolId, row.gramsPerItem]),
        );
        setRows(
            group.spoolIds
                .filter((id) => {
                    const spool = spoolsById.get(id);
                    return Boolean(spool && !spool.archivedAt);
                })
                .map((id) => ({
                    spoolId: id,
                    gramsPerItem: existingWeights.get(id) ?? "",
                })),
        );
    };

    const usedIds = new Set(rows.map((row) => row.spoolId));
    const availableToAdd = spools.filter(
        (spool) => !spool.archivedAt && !usedIds.has(spool.id),
    );

    const numericQty = Number(quantity) || 0;
    const enteredDate = dayjs(printedAt);
    const isoDate = enteredDate.isValid()
        ? enteredDate.toISOString()
        : new Date().toISOString();

    const rowPreviews = rows.map((row, index) => {
        const spool = spoolsById.get(row.spoolId);
        const grams = Number(row.gramsPerItem) || 0;
        const total =
            numericQty > 0 && grams > 0
                ? getPrintTotal({ quantity: numericQty, gramsPerItem: grams })
                : 0;
        const cost =
            spool && total > 0
                ? getEstimatedPrintCost(spool, {
                      quantity: numericQty,
                      gramsPerItem: grams,
                  })
                : undefined;
        const projected =
            spool && total > 0
                ? calculateBalance(
                      spool,
                      [
                          ...prints.filter(
                              (record) =>
                                  record.spoolId === spool.id &&
                                  record.id !== row.recordId,
                          ),
                          {
                              id: row.recordId ?? `preview-${index}`,
                              spoolId: spool.id,
                              projectName: projectName || "Preview",
                              quantity: numericQty,
                              gramsPerItem: grams,
                              printedAt: isoDate,
                              createdAt: isoDate,
                              updatedAt: isoDate,
                          },
                      ],
                      adjustments.filter(
                          (record) => record.spoolId === spool.id,
                      ),
                  )
                : undefined;
        return { total, cost, projected };
    });

    const totalUsedG = rowPreviews.reduce((sum, item) => sum + item.total, 0);
    const pricedCosts = rowPreviews
        .map((item) => item.cost)
        .filter((cost): cost is number => cost !== undefined);
    const totalEstimatedCost =
        pricedCosts.length > 0
            ? pricedCosts.reduce((sum, value) => sum + value, 0)
            : undefined;
    const belowZeroSpools = rows
        .map((row, index) => ({
            spool: spoolsById.get(row.spoolId),
            projected: rowPreviews[index]?.projected,
        }))
        .filter((item) => item.projected !== undefined && item.projected < 0);

    const persist = async () => {
        const result = await saveAmsPrint(
            {
                projectName: projectName.trim(),
                quantity: Number(quantity),
                printedAt: dayjs(printedAt).toISOString(),
                notes,
                spools: rows.map((row) => ({
                    recordId: row.recordId,
                    spoolId: row.spoolId,
                    gramsPerItem: Number(row.gramsPerItem),
                })),
            },
            amsPrintId,
        );
        notifications.show({
            color: "teal",
            title: editing ? "AMS print updated" : "AMS print logged",
            message: `${formatGrams(totalUsedG)} deducted across ${result.records.length} ${result.records.length === 1 ? "spool" : "spools"}.`,
        });
        onClose();
    };

    const handleSubmit = (event: React.FormEvent) => {
        event.preventDefault();
        setError(null);

        if (!projectName.trim()) {
            setError("Enter what you printed.");
            return;
        }
        if (
            typeof quantity !== "number" ||
            !Number.isInteger(quantity) ||
            quantity <= 0
        ) {
            setError("Quantity must be a positive whole number.");
            return;
        }
        if (!dayjs(printedAt).isValid()) {
            setOptionsOpen(true);
            setError("Enter a valid date and time.");
            return;
        }
        if (rows.length === 0) {
            setError("Add at least one spool for this AMS print.");
            return;
        }
        const invalidWeight = rows.some(
            (row) =>
                typeof row.gramsPerItem !== "number" || row.gramsPerItem <= 0,
        );
        if (invalidWeight) {
            setError("Enter grams per item greater than 0 for every spool.");
            return;
        }

        if (belowZeroSpools.length > 0) {
            const names = belowZeroSpools
                .map((item) => item.spool?.name)
                .filter(Boolean)
                .join(", ");
            modals.openConfirmModal({
                title: "One or more spools will go below zero",
                children: (
                    <Text size="sm">
                        This print will leave {names || "a spool"} with a
                        negative balance.
                    </Text>
                ),
                labels: {
                    confirm: editing ? "Save AMS print" : "Log AMS print",
                    cancel: "Go back",
                },
                confirmProps: { color: "red" },
                onConfirm: () => void persist(),
            });
            return;
        }

        void persist();
    };

    return (
        <Drawer
            opened={opened}
            onClose={onClose}
            title={editing ? "Edit AMS print" : "Log AMS print"}
            size="lg"
            classNames={{
                content: "form-drawer-content",
                header: "form-drawer-header",
                body: "form-drawer-body",
                title: "form-drawer-title",
            }}
        >
            <form className="drawer-form" onSubmit={handleSubmit} noValidate>
                <div className="drawer-form-fields">
                    {error ? (
                        <p className="ams-form-error" role="alert">
                            {error}
                        </p>
                    ) : null}

                    {!editing && amsGroups.length > 0 ? (
                        <div className="ams-group-preload">
                            <Select
                                label="Load from AMS group (optional)"
                                placeholder="Manual spool selection"
                                clearable
                                data={amsGroups.map((group) => ({
                                    value: group.id,
                                    label: `${group.name} (${group.spoolIds.length})`,
                                }))}
                                value={selectedGroupId}
                                onChange={applyGroup}
                            />
                            <p className="ams-helper-text">
                                Loading a group only pre-fills spools — you can
                                freely remove, swap, or add spools outside the
                                group.
                            </p>
                        </div>
                    ) : null}

                    <div className="field-grid field-grid--spool-primary">
                        <TextInput
                            label="Project"
                            placeholder="e.g. Multi-color logo"
                            withAsterisk
                            value={projectName}
                            onChange={(event) =>
                                setProjectName(event.currentTarget.value)
                            }
                        />
                        <NumberInput
                            label="Quantity"
                            min={1}
                            step={1}
                            allowDecimal={false}
                            withAsterisk
                            value={quantity}
                            onChange={setQuantity}
                        />
                    </div>

                    <div className="ams-slot-builder">
                        <span className="field-label">
                            Spools used ({rows.length})
                        </span>

                        {rows.length > 0 ? (
                            <div className="ams-print-rows">
                                {rows.map((row, index) => {
                                    const spool = spoolsById.get(row.spoolId);
                                    const preview = rowPreviews[index];
                                    const swapOptions = spools
                                        .filter(
                                            (candidate) =>
                                                (!candidate.archivedAt ||
                                                    candidate.id ===
                                                        row.spoolId) &&
                                                (!usedIds.has(candidate.id) ||
                                                    candidate.id ===
                                                        row.spoolId),
                                        )
                                        .map((candidate) => ({
                                            value: candidate.id,
                                            label: candidate.name,
                                        }));

                                    return (
                                        <div
                                            key={`${row.spoolId}-${index}`}
                                            className="ams-print-row"
                                        >
                                            <div className="ams-print-row-head">
                                                <SpoolSwatch
                                                    size="small"
                                                    color={spool?.color}
                                                />
                                                <Select
                                                    className="ams-print-row-select"
                                                    aria-label={`Spool ${index + 1}`}
                                                    searchable
                                                    allowDeselect={false}
                                                    data={swapOptions}
                                                    value={row.spoolId}
                                                    onChange={(nextId) => {
                                                        if (!nextId) return;
                                                        setRows((prev) =>
                                                            prev.map(
                                                                (item, idx) =>
                                                                    idx ===
                                                                    index
                                                                        ? {
                                                                              ...item,
                                                                              spoolId:
                                                                                  nextId,
                                                                          }
                                                                        : item,
                                                            ),
                                                        );
                                                    }}
                                                />
                                                <NumberInput
                                                    className="ams-print-row-grams"
                                                    aria-label={`Grams per item for ${spool?.name ?? `spool ${index + 1}`}`}
                                                    placeholder="g / item"
                                                    suffix=" g"
                                                    min={0.01}
                                                    decimalScale={2}
                                                    value={row.gramsPerItem}
                                                    onChange={(next) =>
                                                        setRows((prev) =>
                                                            prev.map(
                                                                (item, idx) =>
                                                                    idx ===
                                                                    index
                                                                        ? {
                                                                              ...item,
                                                                              gramsPerItem:
                                                                                  next,
                                                                          }
                                                                        : item,
                                                            ),
                                                        )
                                                    }
                                                />
                                                <ActionIcon
                                                    variant="subtle"
                                                    color="gray"
                                                    aria-label={`Remove ${spool?.name ?? "spool"}`}
                                                    onClick={() =>
                                                        setRows((prev) =>
                                                            prev.filter(
                                                                (_, idx) =>
                                                                    idx !==
                                                                    index,
                                                            ),
                                                        )
                                                    }
                                                >
                                                    <IconX size={16} />
                                                </ActionIcon>
                                            </div>
                                            {preview.projected !== undefined ? (
                                                <p
                                                    className={`ams-print-row-meta${preview.projected < 0 ? " is-danger" : ""}`}
                                                >
                                                    Used{" "}
                                                    {formatGrams(preview.total)}{" "}
                                                    · Remaining after{" "}
                                                    {formatGrams(
                                                        preview.projected,
                                                    )}
                                                </p>
                                            ) : null}
                                        </div>
                                    );
                                })}
                            </div>
                        ) : (
                            <p className="ams-helper-text">
                                Select spools below (or load an AMS group above)
                                to record a multi-color print.
                            </p>
                        )}

                        <Select
                            label="Add spool"
                            placeholder={
                                availableToAdd.length > 0
                                    ? "Choose any active spool"
                                    : "No more active spools available"
                            }
                            searchable
                            disabled={availableToAdd.length === 0}
                            leftSection={<IconPlus size={15} />}
                            data={availableToAdd.map((spool) => ({
                                value: spool.id,
                                label: spool.name,
                            }))}
                            value={addingSpoolId}
                            onChange={(picked) => {
                                if (!picked) return;
                                setRows((prev) => [
                                    ...prev,
                                    { spoolId: picked, gramsPerItem: "" },
                                ]);
                                setAddingSpoolId(null);
                            }}
                        />
                    </div>

                    <div className="form-summary" aria-live="polite">
                        <div>
                            <span>Spools</span>
                            <strong>{rows.length}</strong>
                        </div>
                        <div>
                            <span>Total used</span>
                            <strong>{formatGrams(totalUsedG)}</strong>
                        </div>
                        <div>
                            <span>Estimated cost</span>
                            <strong>
                                {totalEstimatedCost !== undefined
                                    ? formatPrice(totalEstimatedCost)
                                    : "Not priced"}
                            </strong>
                        </div>
                    </div>

                    {belowZeroSpools.length > 0 ? (
                        <Alert
                            color="red"
                            variant="light"
                            icon={<IconAlertTriangle size={17} />}
                        >
                            One or more selected spools will drop below zero.
                        </Alert>
                    ) : null}

                    <div className="form-disclosure">
                        <button
                            type="button"
                            className="disclosure-button"
                            aria-expanded={optionsOpen}
                            aria-controls="ams-print-options"
                            onClick={() => setOptionsOpen((open) => !open)}
                        >
                            More options
                            <IconChevronDown
                                size={17}
                                aria-hidden="true"
                                data-open={optionsOpen || undefined}
                            />
                        </button>

                        {optionsOpen ? (
                            <div
                                id="ams-print-options"
                                className="disclosure-content"
                            >
                                <DateTimePicker
                                    label="Printed at"
                                    valueFormat="D MMM YYYY, h:mm A"
                                    withAsterisk
                                    value={printedAt}
                                    onChange={(value) =>
                                        setPrintedAt(
                                            value ?? dateTimeInputValue(),
                                        )
                                    }
                                />
                                <Textarea
                                    label="Notes"
                                    placeholder="Settings, purge notes, or outcome"
                                    minRows={3}
                                    value={notes}
                                    onChange={(event) =>
                                        setNotes(event.currentTarget.value)
                                    }
                                />
                            </div>
                        ) : null}
                    </div>
                </div>

                <div className="drawer-form-footer">
                    <Button variant="default" onClick={onClose}>
                        Cancel
                    </Button>
                    <Button type="submit">
                        {editing ? "Save changes" : "Log AMS print"}
                    </Button>
                </div>
            </form>
        </Drawer>
    );
}
