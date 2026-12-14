import * as Dialog from "@radix-ui/react-dialog";
import { useState } from "react";
import { DayPicker } from "react-day-picker";
import { vi } from "react-day-picker/locale";
import "react-day-picker/style.css";
import { SearchIcon } from "./SearchIcon";
import { vietnamDateLabel, vietnamTimeZone } from "../search-criteria";

const calendarDayLabel = new Intl.DateTimeFormat("vi-VN", {
  timeZone: vietnamTimeZone,
  dateStyle: "full",
});

export function RentalDateField({
  id,
  label,
  date,
  invalid,
  onChange,
}: {
  id: string;
  label: string;
  date: Date | undefined;
  invalid: boolean;
  onChange: (date: Date) => void;
}) {
  const [open, setOpen] = useState(false);

  return (
    <Dialog.Root open={open} onOpenChange={setOpen}>
      <Dialog.Trigger asChild>
        <button
          id={id}
          type="button"
          className="search-date-trigger"
          aria-invalid={invalid || undefined}
          aria-label={
            label + ": " + (date ? calendarDayLabel.format(date) : "Chọn ngày")
          }
        >
          <SearchIcon name="calendar" size={16} />
          {date ? vietnamDateLabel(date) : label}
        </button>
      </Dialog.Trigger>
      <Dialog.Portal>
        <Dialog.Overlay className="ui-dialog-overlay" />
        <Dialog.Content
          aria-describedby={undefined}
          className="ui-dialog search-calendar fixed top-1/2 left-1/2 z-50 max-h-[90dvh] w-max max-w-[calc(100vw-2rem)] -translate-1/2 overflow-y-auto p-3"
        >
          <div className="mb-3 flex items-center justify-between gap-4">
            <Dialog.Title className="font-bold">{label}</Dialog.Title>
            <Dialog.Close asChild>
              <button type="button" className="ui-button">
                Đóng
              </button>
            </Dialog.Close>
          </div>
          <DayPicker
            mode="single"
            locale={vi}
            timeZone={vietnamTimeZone}
            defaultMonth={date}
            selected={date}
            labels={{
              labelNav: () => "Điều hướng lịch",
              labelPrevious: () => "Tháng trước",
              labelNext: () => "Tháng sau",
              labelDayButton: (day, { today, selected }) =>
                `${calendarDayLabel.format(day)}${today ? ", hôm nay" : ""}${selected ? ", đã chọn" : ""}`,
            }}
            onSelect={(day) => {
              if (day) {
                onChange(day);
                setOpen(false);
              }
            }}
          />
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
