import {
    Alert,
    Button,
    Drawer,
    NumberInput,
    SegmentedControl,
    Select,
    Text,
    TextInput,
} from "@mantine/core";
import { DateTimePicker } from "@mantine/dates";
import { useForm } from "@mantine/form";
import { modals } from "@mantine/modals";
import { notifications } from "@mantine/notifications";
import { IconAlertTriangle } from "@tabler/icons-react";
import dayjs from "dayjs";
import { useEffect } from "react";

import { createId, db } from "../db";
import type {
    AdjustmentKind,
    AdjustmentRecord,
    PrintRecord,
    Spool,
} from "../types";
import { calculateBalance } from "../utils/filament";
import { dateTimeInputValue, formatGrams } from "../utils/format";

interface AdjustmentFormValues {
    spoolId: string;
    kind: AdjustmentKind;
    amountG: number | string;
    reason: string;
    adjustedAt: string;
}

interface AdjustmentFormDrawerProps {
    opened: boolean;
    onClose: () => void;
    spools: Spool[];
    prints: PrintRecord[];
    adjustments: AdjustmentRecord[];
    record?: AdjustmentRecord;
    initialSpoolId?: string;
    lockSpool?: boolean;
}

const KIND_OPTIONS = [
    { value: "add", label: "Add" },
    { value: "remove", label: "Remove" },
    { value: "set", label: "Set remaining" },
];

export function AdjustmentFormDrawer({
    opened,
    onClose,
    spools,
    prints,
    adjustments,
    record,
    initialSpoolId,
    lockSpool = false,
}: AdjustmentFormDrawerProps) {
    const activeSpools = spools.filter(
        (spool) => !spool.archivedAt || spool.id === record?.spoolId,
    );
    const initialValues = (): AdjustmentFormValues => ({
        spoolId: record?.spoolId ?? initialSpoolId ?? activeSpools[0]?.id ?? "",
        kind: record?.kind ?? "remove",
        amountG: record?.amountG ?? "",
        reason: record?.reason ?? "",
        adjustedAt: dateTimeInputValue(record?.adjustedAt),
    });
    const form = useForm<AdjustmentFormValues>({
        mode: "controlled",
        initialValues: initialValues(),
        validate: {
            spoolId: (value) => (value ? null : "Choose a spool"),
            amountG: (value, values) =>
                typeof value === "number" &&
                (values.kind === "set" ? value >= 0 : value > 0)
                    ? null
                    : values.kind === "set"
                      ? "Weight cannot be negative"
                      : "Enter an amount above zero",
            reason: (value) =>
                value.trim() ? null : "Add a reason for this change",
            adjustedAt: (value) =>
                dayjs(value).isValid() ? null : "Enter a valid date and time",
        },
    });

    useEffect(() => {
        if (opened) form.setValues(initialValues());
        // Reset only when the selected record or requested spool changes.
        // oxlint-disable-next-line react-hooks/exhaustive-deps
    }, [opened, record?.id, initialSpoolId]);

    const selectedSpool = spools.find(({ id }) => id === form.values.spoolId);
    const enteredDate = dayjs(form.values.adjustedAt);
    const candidate: AdjustmentRecord | undefined =
        selectedSpool && enteredDate.isValid()
            ? {
                  id: record?.id ?? "preview",
                  spoolId: selectedSpool.id,
                  kind: form.values.kind,
                  amountG: Number(form.values.amountG) || 0,
                  reason: form.values.reason,
                  adjustedAt: enteredDate.toISOString(),
                  createdAt: record?.createdAt ?? new Date().toISOString(),
                  updatedAt: new Date().toISOString(),
              }
            : undefined;
    const projectedBalance =
        selectedSpool && candidate
            ? calculateBalance(
                  selectedSpool,
                  prints.filter(({ spoolId }) => spoolId === selectedSpool.id),
                  [
                      ...adjustments.filter(
                          ({ id, spoolId }) =>
                              spoolId === selectedSpool.id &&
                              id !== record?.id &&
                              id !== candidate.id,
                      ),
                      candidate,
                  ],
              )
            : 0;

    const persist = async (values: AdjustmentFormValues) => {
        const now = new Date().toISOString();
        const next: AdjustmentRecord = {
            id: record?.id ?? createId(),
            spoolId: values.spoolId,
            kind: values.kind,
            amountG: Number(values.amountG),
            reason: values.reason.trim(),
            adjustedAt: dayjs(values.adjustedAt).toISOString(),
            createdAt: record?.createdAt ?? now,
            updatedAt: now,
        };
        await db.adjustments.put(next);
        notifications.show({
            color: "teal",
            title: record ? "Adjustment updated" : "Stock adjusted",
            message: `${selectedSpool?.name} now has ${formatGrams(projectedBalance)} remaining.`,
        });
        onClose();
    };

    const save = form.onSubmit((values) => {
        if (projectedBalance < 0) {
            modals.openConfirmModal({
                title: "This spool will go below zero",
                children: (
                    <Text size="sm">
                        The new balance will be {formatGrams(projectedBalance)}.
                    </Text>
                ),
                labels: { confirm: "Save adjustment", cancel: "Go back" },
                confirmProps: { color: "red" },
                onConfirm: () => void persist(values),
            });
            return;
        }
        void persist(values);
    });

    return (
        <Drawer
            opened={opened}
            onClose={onClose}
            title={record ? "Edit adjustment" : "Adjust stock"}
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
                        data={activeSpools.map((spool) => ({
                            value: spool.id,
                            label: spool.name,
                        }))}
                        searchable
                        disabled={lockSpool}
                        withAsterisk
                        {...form.getInputProps("spoolId")}
                    />

                    <div className="form-field">
                        <span
                            className="field-label"
                            id="adjustment-kind-label"
                        >
                            Type
                        </span>
                        <SegmentedControl
                            fullWidth
                            aria-labelledby="adjustment-kind-label"
                            data={KIND_OPTIONS}
                            value={form.values.kind}
                            onChange={(value) =>
                                form.setFieldValue(
                                    "kind",
                                    value as AdjustmentKind,
                                )
                            }
                        />
                    </div>

                    <NumberInput
                        label={
                            form.values.kind === "set"
                                ? "Actual remaining weight"
                                : "Amount"
                        }
                        suffix=" g"
                        min={form.values.kind === "set" ? 0 : 0.01}
                        decimalScale={2}
                        withAsterisk
                        {...form.getInputProps("amountG")}
                    />
                    <TextInput
                        label="Reason"
                        placeholder="e.g. Scale reading or purge waste"
                        withAsterisk
                        {...form.getInputProps("reason")}
                    />
                    <DateTimePicker
                        label="Date"
                        valueFormat="D MMM YYYY, h:mm A"
                        withAsterisk
                        {...form.getInputProps("adjustedAt")}
                    />

                    <div
                        className="form-summary form-summary--single"
                        aria-live="polite"
                    >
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
                </div>

                <div className="drawer-form-footer">
                    <Button variant="default" onClick={onClose}>
                        Cancel
                    </Button>
                    <Button type="submit">
                        {record ? "Save changes" : "Save adjustment"}
                    </Button>
                </div>
            </form>
        </Drawer>
    );
}
