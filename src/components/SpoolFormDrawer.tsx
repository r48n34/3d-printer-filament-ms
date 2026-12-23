import {
    Button,
    ColorInput,
    Drawer,
    NumberInput,
    Select,
    Textarea,
    TextInput,
} from "@mantine/core";
import { DateInput } from "@mantine/dates";
import { useForm } from "@mantine/form";
import { notifications } from "@mantine/notifications";
import { IconChevronDown } from "@tabler/icons-react";
import { useEffect, useState } from "react";

import { createId, db } from "../db";
import { type Material, MATERIALS, type Spool } from "../types";

interface SpoolFormValues {
    name: string;
    initialWeightG: number | string;
    material: string;
    customMaterial: string;
    color: string;
    brand: string;
    purchaseDate: string | null;
    purchasePrice: number | string;
    purchaseCurrency: string;
    notes: string;
}

interface SpoolFormDrawerProps {
    opened: boolean;
    onClose: () => void;
    spool?: Spool;
}

const getInitialValues = (spool?: Spool): SpoolFormValues => ({
    name: spool?.name ?? "",
    initialWeightG: spool?.initialWeightG ?? 1000,
    material: spool?.material ?? "PETG",
    customMaterial: spool?.customMaterial ?? "",
    color: spool?.color ?? "",
    brand: spool?.brand ?? "",
    purchaseDate: spool?.purchaseDate ?? null,
    purchasePrice: spool?.purchasePrice ?? "",
    purchaseCurrency: spool?.purchaseCurrency ?? "HKD",
    notes: spool?.notes ?? "",
});

const clean = (value: string) => value.trim() || undefined;

const hasOptionalDetails = (spool?: Spool) =>
    Boolean(
        spool?.brand ||
        spool?.color ||
        spool?.purchaseDate ||
        spool?.purchasePrice !== undefined ||
        spool?.notes,
    );

export function SpoolFormDrawer({
    opened,
    onClose,
    spool,
}: SpoolFormDrawerProps) {
    const [detailsOpen, setDetailsOpen] = useState(false);
    const form = useForm<SpoolFormValues>({
        mode: "controlled",
        initialValues: getInitialValues(spool),
        validate: {
            name: (value) => (value.trim() ? null : "Enter a spool name"),
            initialWeightG: (value) =>
                typeof value === "number" && value > 0
                    ? null
                    : "Starting weight must be greater than 0",
            customMaterial: (value, values) =>
                values.material === "Other" && !value.trim()
                    ? "Enter the material name"
                    : null,
            purchasePrice: (value) =>
                value === "" || (typeof value === "number" && value >= 0)
                    ? null
                    : "Price cannot be negative",
            purchaseCurrency: (value, values) =>
                values.purchasePrice === "" ||
                /^[a-zA-Z]{3}$/.test(value.trim())
                    ? null
                    : "Use a 3-letter currency code",
        },
    });

    useEffect(() => {
        if (opened) {
            form.setValues(getInitialValues(spool));
            setDetailsOpen(hasOptionalDetails(spool));
        }
        // Reset only when a different spool is selected or the drawer opens.
        // oxlint-disable-next-line react-hooks/exhaustive-deps
    }, [opened, spool?.id]);

    const save = form.onSubmit(async (values) => {
        const now = new Date().toISOString();
        const next: Spool = {
            id: spool?.id ?? createId(),
            name: values.name.trim(),
            initialWeightG: Number(values.initialWeightG),
            material: values.material as Material,
            customMaterial:
                values.material === "Other"
                    ? clean(values.customMaterial)
                    : undefined,
            color: clean(values.color),
            brand: clean(values.brand),
            purchaseDate: values.purchaseDate ?? undefined,
            purchasePrice:
                values.purchasePrice === ""
                    ? undefined
                    : Number(values.purchasePrice),
            purchaseCurrency:
                values.purchasePrice === ""
                    ? undefined
                    : values.purchaseCurrency.trim().toUpperCase(),
            notes: clean(values.notes),
            archivedAt: spool?.archivedAt,
            createdAt: spool?.createdAt ?? now,
            updatedAt: now,
        };

        await db.spools.put(next);
        notifications.show({
            color: "teal",
            message: spool ? "Spool updated." : "Spool added.",
        });
        onClose();
    });

    return (
        <Drawer
            opened={opened}
            onClose={onClose}
            title={spool ? "Edit spool" : "Add spool"}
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
                    <div className="field-grid field-grid--spool-primary">
                        <TextInput
                            label="Spool name"
                            placeholder="e.g. Copper PLA"
                            withAsterisk
                            {...form.getInputProps("name")}
                        />
                        <NumberInput
                            label="Starting weight"
                            suffix=" g"
                            min={0.01}
                            decimalScale={2}
                            withAsterisk
                            {...form.getInputProps("initialWeightG")}
                        />
                    </div>

                    <Select
                        label="Material"
                        data={[...MATERIALS]}
                        allowDeselect={false}
                        {...form.getInputProps("material")}
                    />

                    {form.values.material === "Other" ? (
                        <TextInput
                            label="Custom material"
                            placeholder="e.g. PCTG"
                            withAsterisk
                            {...form.getInputProps("customMaterial")}
                        />
                    ) : null}

                    <div className="form-disclosure">
                        <button
                            type="button"
                            className="disclosure-button"
                            aria-expanded={detailsOpen}
                            aria-controls="spool-details"
                            onClick={() => setDetailsOpen((open) => !open)}
                        >
                            Details
                            <IconChevronDown
                                size={17}
                                aria-hidden="true"
                                data-open={detailsOpen || undefined}
                            />
                        </button>

                        {detailsOpen ? (
                            <div
                                id="spool-details"
                                className="disclosure-content"
                            >
                                <TextInput
                                    label="Brand"
                                    placeholder="Optional"
                                    {...form.getInputProps("brand")}
                                />
                                <ColorInput
                                    label="Filament color"
                                    placeholder="Choose or enter a color"
                                    format="hex"
                                    swatches={[
                                        "#111827",
                                        "#f8fafc",
                                        "#dc2626",
                                        "#ea580c",
                                        "#eab308",
                                        "#16a34a",
                                        "#2563eb",
                                        "#7c3aed",
                                    ]}
                                    {...form.getInputProps("color")}
                                />
                                <DateInput
                                    label="Purchase date"
                                    placeholder="Optional"
                                    clearable
                                    valueFormat="D MMM YYYY"
                                    {...form.getInputProps("purchaseDate")}
                                />
                                <div className="field-grid field-grid--price">
                                    <NumberInput
                                        label="Purchase price"
                                        min={0}
                                        decimalScale={2}
                                        {...form.getInputProps("purchasePrice")}
                                    />
                                    <TextInput
                                        label="Currency"
                                        maxLength={3}
                                        {...form.getInputProps(
                                            "purchaseCurrency",
                                        )}
                                    />
                                </div>
                                <Textarea
                                    label="Notes"
                                    placeholder="Storage location, batch, or other details"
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
                        {spool ? "Save changes" : "Add spool"}
                    </Button>
                </div>
            </form>
        </Drawer>
    );
}
