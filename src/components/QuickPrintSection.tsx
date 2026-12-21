import {
    Alert,
    Button,
    NumberInput,
    Select,
    Text,
    TextInput,
} from "@mantine/core";
import { useForm } from "@mantine/form";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import {
    IconAlertTriangle,
    IconArrowUpRight,
    IconDisc,
} from "@tabler/icons-react";
import { useEffect } from "react";

import { savePrintRecord } from "../services/printRecords";
import type { AdjustmentRecord, PrintRecord, Spool } from "../types";
import {
    calculateBalance,
    getEstimatedPrintCost,
    getPrintTotal,
} from "../utils/filament";
import { formatGrams, formatMoney } from "../utils/format";

interface QuickPrintValues {
    spoolId: string;
    projectName: string;
    quantity: number | string;
    gramsPerItem: number | string;
}

interface QuickPrintSectionProps {
    spools: Spool[];
    prints: PrintRecord[];
    adjustments: AdjustmentRecord[];
    onAddSpool: () => void;
}

export function QuickPrintSection({
    spools,
    prints,
    adjustments,
    onAddSpool,
}: QuickPrintSectionProps) {
    const activeSpools = spools.filter((spool) => !spool.archivedAt);
    const form = useForm<QuickPrintValues>({
        mode: "controlled",
        initialValues: {
            spoolId: activeSpools[0]?.id ?? "",
            projectName: "",
            quantity: 1,
            gramsPerItem: "",
        },
        validate: {
            spoolId: (value) => (value ? null : "Choose a spool"),
            projectName: (value) =>
                value.trim() ? null : "Enter what you printed",
            quantity: (value) =>
                typeof value === "number" &&
                Number.isInteger(value) &&
                value > 0
                    ? null
                    : "Use a whole number",
            gramsPerItem: (value) =>
                typeof value === "number" && value > 0
                    ? null
                    : "Enter grams per item",
        },
    });

    const activeSpoolIds = activeSpools.map(({ id }) => id).join("|");

    useEffect(() => {
        const selectedIsActive = activeSpools.some(
            ({ id }) => id === form.values.spoolId,
        );
        if (!selectedIsActive) {
            form.setFieldValue("spoolId", activeSpools[0]?.id ?? "");
        }
        // Reset only when a selected spool leaves the active inventory.
        // oxlint-disable-next-line react-hooks/exhaustive-deps
    }, [activeSpoolIds]);

    const total = getPrintTotal({
        quantity: Number(form.values.quantity) || 0,
        gramsPerItem: Number(form.values.gramsPerItem) || 0,
    });
    const selectedSpool = activeSpools.find(
        ({ id }) => id === form.values.spoolId,
    );
    const candidate: PrintRecord | undefined = selectedSpool
        ? {
              id: "quick-preview",
              spoolId: selectedSpool.id,
              projectName: form.values.projectName,
              quantity: Number(form.values.quantity) || 0,
              gramsPerItem: Number(form.values.gramsPerItem) || 0,
              printedAt: new Date().toISOString(),
              createdAt: new Date().toISOString(),
              updatedAt: new Date().toISOString(),
          }
        : undefined;
    const projectedBalance =
        selectedSpool && candidate
            ? calculateBalance(
                  selectedSpool,
                  [
                      ...prints.filter(
                          ({ spoolId }) => spoolId === selectedSpool.id,
                      ),
                      candidate,
                  ],
                  adjustments.filter(
                      ({ spoolId }) => spoolId === selectedSpool.id,
                  ),
              )
            : 0;
    const estimatedCost =
        selectedSpool && candidate
            ? getEstimatedPrintCost(selectedSpool, candidate)
            : undefined;

    const persist = async (values: QuickPrintValues) => {
        const record = await savePrintRecord({
            spoolId: values.spoolId,
            projectName: values.projectName,
            quantity: Number(values.quantity),
            gramsPerItem: Number(values.gramsPerItem),
            printedAt: new Date().toISOString(),
        });
        notifications.show({
            color: "teal",
            title: "Print added to history",
            message: `${formatGrams(getPrintTotal(record))} deducted from ${selectedSpool?.name}.`,
        });
        form.setValues({
            spoolId: values.spoolId,
            projectName: "",
            quantity: 1,
            gramsPerItem: "",
        });
        form.resetDirty();
    };

    const submit = form.onSubmit((values) => {
        if (projectedBalance < 0) {
            modals.openConfirmModal({
                title: "This spool will go below zero",
                children: (
                    <Text size="sm">
                        The new balance will be {formatGrams(projectedBalance)}.
                        Add this print anyway?
                    </Text>
                ),
                labels: { confirm: "Add print", cancel: "Go back" },
                confirmProps: { color: "red" },
                onConfirm: () => void persist(values),
            });
            return;
        }
        void persist(values);
    });

    return (
        <section
            className="quick-print-section"
            aria-labelledby="quick-print-title"
        >
            <div className="quick-print-heading">
                <div className="quick-print-copy">
                    <h2 id="quick-print-title">Log a print</h2>
                    <p>Record what you finished. We will update the spool balance.</p>
                </div>
            </div>

            {activeSpools.length ? (
                <form className="quick-print-form" onSubmit={submit} noValidate>
                    <Select
                        className="quick-field quick-field--spool"
                        label="Filament spool"
                        placeholder="Choose a spool"
                        data={activeSpools.map((spool) => {
                            const balance = getSpoolBalance(
                                spool,
                                prints,
                                adjustments,
                            );
                            return {
                                value: spool.id,
                                label: `${spool.name} · ${balance < 0 ? `${formatGrams(balance)} (below zero)` : `${formatGrams(balance)} left`}`,
                            };
                        })}
                        searchable
                        withAsterisk
                        leftSection={<IconDisc size={16} />}
                        {...form.getInputProps("spoolId")}
                    />
                    <TextInput
                        className="quick-field quick-field--project"
                        label="What did you print?"
                        placeholder="e.g. Desk organizer"
                        withAsterisk
                        {...form.getInputProps("projectName")}
                    />
                    <NumberInput
                        className="quick-field quick-field--number"
                        label="Quantity"
                        min={1}
                        step={1}
                        allowDecimal={false}
                        withAsterisk
                        {...form.getInputProps("quantity")}
                    />
                    <NumberInput
                        className="quick-field quick-field--number"
                        label="Grams per item"
                        suffix=" g"
                        min={0.01}
                        decimalScale={2}
                        withAsterisk
                        {...form.getInputProps("gramsPerItem")}
                    />
                    <div className="quick-total" aria-live="polite">
                        <div>
                            <span>Material used</span>
                            <strong>{formatGrams(total)}</strong>
                        </div>
                        <div>
                            <span>Estimated cost</span>
                            <strong>
                                {estimatedCost !== undefined
                                    ? formatMoney(
                                          estimatedCost,
                                          selectedSpool?.purchaseCurrency,
                                      )
                                    : "Not priced"}
                            </strong>
                        </div>
                    </div>
                    {projectedBalance < 0 && total > 0 ? (
                        <Alert
                            className="quick-print-alert"
                            color="red"
                            variant="light"
                            icon={<IconAlertTriangle size={17} />}
                        >
                            This would leave {selectedSpool?.name} at{" "}
                            {formatGrams(projectedBalance)}.
                        </Alert>
                    ) : null}
                    <div className="quick-print-actions">
                        <p className="quick-print-hint">
                            {selectedSpool?.purchasePrice === undefined
                                ? "Add a purchase price to estimate material cost."
                                : "Estimated from the spool purchase price. You can edit this entry in History."}
                        </p>
                        <button className="quick-submit" type="submit">
                            Log print
                            <IconArrowUpRight size={17} />
                        </button>
                    </div>
                </form>
            ) : (
                <div className="quick-print-empty">
                    <h3>
                        {spools.length
                            ? "All spools are archived"
                            : "Nothing to deduct yet"}
                    </h3>
                    <p>
                        {spools.length
                            ? "Restore an archived spool or add a new one to log a print."
                            : "Add a spool to your shelf first, then come back to log your first print."}
                    </p>
                    <Button
                        variant="filled"
                        onClick={onAddSpool}
                        leftSection={<IconDisc size={17} />}
                    >
                        Add spool
                    </Button>
                </div>
            )}
        </section>
    );
}

function getSpoolBalance(
    spool: Spool,
    prints: PrintRecord[],
    adjustments: AdjustmentRecord[],
) {
    return calculateBalance(
        spool,
        prints.filter((record) => record.spoolId === spool.id),
        adjustments.filter((record) => record.spoolId === spool.id),
    );
}
