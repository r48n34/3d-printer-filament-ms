import {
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
import { useForm } from "@mantine/form";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import { IconAlertTriangle, IconChevronDown } from "@tabler/icons-react";
import dayjs from "dayjs";
import { useEffect, useState } from "react";

import { savePrintRecord } from "../services/printRecords";
import type { AdjustmentRecord, PrintRecord, Spool } from "../types";
import {
    calculateBalance,
    getEstimatedPrintCost,
    getPrintTotal,
} from "../utils/filament";
import { dateTimeInputValue, formatGrams, formatMoney } from "../utils/format";

interface PrintFormValues {
    spoolId: string;
    projectName: string;
    quantity: number | string;
    gramsPerItem: number | string;
    printedAt: string;
    notes: string;
}

interface PrintFormDrawerProps {
    opened: boolean;
    onClose: () => void;
    spools: Spool[];
    prints: PrintRecord[];
    adjustments: AdjustmentRecord[];
    record?: PrintRecord;
    initialSpoolId?: string;
    lockSpool?: boolean;
}

export function PrintFormDrawer({
    opened,
    onClose,
    spools,
    prints,
    adjustments,
    record,
    initialSpoolId,
    lockSpool = false,
}: PrintFormDrawerProps) {
    const [optionsOpen, setOptionsOpen] = useState(false);
    const activeSpools = spools.filter(
        (spool) => !spool.archivedAt || spool.id === record?.spoolId,
    );
    const initialValues = (): PrintFormValues => ({
        spoolId: record?.spoolId ?? initialSpoolId ?? activeSpools[0]?.id ?? "",
        projectName: record?.projectName ?? "",
        quantity: record?.quantity ?? 1,
        gramsPerItem: record?.gramsPerItem ?? "",
        printedAt: dateTimeInputValue(record?.printedAt),
        notes: record?.notes ?? "",
    });
    const form = useForm<PrintFormValues>({
        mode: "controlled",
        initialValues: initialValues(),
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
            printedAt: (value) =>
                dayjs(value).isValid() ? null : "Enter a valid date and time",
        },
    });

    useEffect(() => {
        if (opened) {
            form.setValues(initialValues());
            setOptionsOpen(Boolean(record));
        }
        // Reset only when the selected record or requested spool changes.
        // oxlint-disable-next-line react-hooks/exhaustive-deps
    }, [opened, record?.id, initialSpoolId]);

    const selectedSpool = spools.find(({ id }) => id === form.values.spoolId);
    const enteredDate = dayjs(form.values.printedAt);
    const candidate: PrintRecord | undefined =
        selectedSpool && enteredDate.isValid()
            ? {
                  id: record?.id ?? "preview",
                  spoolId: selectedSpool.id,
                  projectName: form.values.projectName,
                  quantity: Number(form.values.quantity) || 0,
                  gramsPerItem: Number(form.values.gramsPerItem) || 0,
                  printedAt: enteredDate.toISOString(),
                  createdAt: record?.createdAt ?? new Date().toISOString(),
                  updatedAt: new Date().toISOString(),
              }
            : undefined;
    const projectedBalance =
        selectedSpool && candidate
            ? calculateBalance(
                  selectedSpool,
                  [
                      ...prints.filter(
                          ({ id, spoolId }) =>
                              spoolId === selectedSpool.id &&
                              id !== record?.id &&
                              id !== candidate.id,
                      ),
                      candidate,
                  ],
                  adjustments.filter(
                      ({ spoolId }) => spoolId === selectedSpool.id,
                  ),
              )
            : 0;
    const total = getPrintTotal({
        quantity: Number(form.values.quantity) || 0,
        gramsPerItem: Number(form.values.gramsPerItem) || 0,
    });
    const estimatedCost =
        selectedSpool && candidate
            ? getEstimatedPrintCost(selectedSpool, candidate)
            : undefined;

    const persist = async (values: PrintFormValues) => {
        const next = await savePrintRecord(
            {
                spoolId: values.spoolId,
                projectName: values.projectName.trim(),
                quantity: Number(values.quantity),
                gramsPerItem: Number(values.gramsPerItem),
                printedAt: dayjs(values.printedAt).toISOString(),
                notes: values.notes,
            },
            record,
        );
        notifications.show({
            color: "teal",
            title: record ? "Print updated" : "Print added",
            message: `${formatGrams(getPrintTotal(next))} deducted from ${selectedSpool?.name}.`,
        });
        onClose();
    };

    const save = form.onSubmit(
        (values) => {
            if (projectedBalance < 0) {
                modals.openConfirmModal({
                    title: "This spool will go below zero",
                    children: (
                        <Text size="sm">
                            The new balance will be{" "}
                            {formatGrams(projectedBalance)}.
                        </Text>
                    ),
                    labels: {
                        confirm: record ? "Save print" : "Log print",
                        cancel: "Go back",
                    },
                    confirmProps: { color: "red" },
                    onConfirm: () => void persist(values),
                });
                return;
            }
            void persist(values);
        },
        (errors) => {
            if (errors.printedAt) setOptionsOpen(true);
        },
    );

    return (
        <Drawer
            opened={opened}
            onClose={onClose}
            title={record ? "Edit print" : "Log print"}
            size="md"
            classNames={{
                content: "form-drawer-content",
                header: "form-drawer-header",
                body: "form-drawer-body",
                title: "form-drawer-title",
            }}
        >
            <form className="drawer-form" onSubmit={save} noValidate>
                <div className="drawer-form-fields">
                    <Select
                        label="Filament spool"
                        placeholder="Choose a spool"
                        data={activeSpools.map((spool) => {
                            const balance = calculateBalance(
                                spool,
                                prints.filter(
                                    (print) => print.spoolId === spool.id,
                                ),
                                adjustments.filter(
                                    (adjustment) =>
                                        adjustment.spoolId === spool.id,
                                ),
                            );
                            return {
                                value: spool.id,
                                label: `${spool.name} · ${formatGrams(balance)} left`,
                            };
                        })}
                        searchable
                        disabled={lockSpool}
                        withAsterisk
                        {...form.getInputProps("spoolId")}
                    />
                    <TextInput
                        label="Project"
                        placeholder="e.g. Desk organizer"
                        withAsterisk
                        {...form.getInputProps("projectName")}
                    />
                    <div className="field-grid field-grid--two">
                        <NumberInput
                            label="Quantity"
                            min={1}
                            step={1}
                            allowDecimal={false}
                            withAsterisk
                            {...form.getInputProps("quantity")}
                        />
                        <NumberInput
                            label="Grams per item"
                            suffix=" g"
                            min={0.01}
                            decimalScale={2}
                            withAsterisk
                            {...form.getInputProps("gramsPerItem")}
                        />
                    </div>

                    <div className="form-summary" aria-live="polite">
                        <div>
                            <span>Total used</span>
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
                        <div>
                            <span>Remaining after</span>
                            <strong
                                className={
                                    projectedBalance < 0 ? "is-danger" : ""
                                }
                            >
                                {selectedSpool
                                    ? formatGrams(projectedBalance)
                                    : "—"}
                            </strong>
                        </div>
                    </div>

                    {projectedBalance < 0 ? (
                        <Alert
                            color="red"
                            variant="light"
                            icon={<IconAlertTriangle size={17} />}
                        >
                            This will leave {selectedSpool?.name} below zero.
                        </Alert>
                    ) : null}

                    <div className="form-disclosure">
                        <button
                            type="button"
                            className="disclosure-button"
                            aria-expanded={optionsOpen}
                            aria-controls="print-options"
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
                                id="print-options"
                                className="disclosure-content"
                            >
                                <DateTimePicker
                                    label="Printed at"
                                    valueFormat="D MMM YYYY, h:mm A"
                                    withAsterisk
                                    {...form.getInputProps("printedAt")}
                                />
                                <Textarea
                                    label="Notes"
                                    placeholder="Settings or outcome"
                                    minRows={3}
                                    {...form.getInputProps("notes")}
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
                        {record ? "Save changes" : "Log print"}
                    </Button>
                </div>
            </form>
        </Drawer>
    );
}
