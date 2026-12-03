import * as Dialog from "@radix-ui/react-dialog";
import { useState } from "react";
import { DayPicker } from "react-day-picker";
import { vi } from "react-day-picker/locale";
import "react-day-picker/style.css";
import { vietnamTimeZone } from "../search-criteria";

const dateLabel = new Intl.DateTimeFormat("vi-VN", {
  timeZone: vietnamTimeZone,
  dateStyle: "medium",
});
const calendarDayLabel = new Intl.DateTimeFormat("vi-VN", {
  timeZone: vietnamTimeZone,
  dateStyle: "full",
});

export function RentalDateField({
  label,
  date,
  onChange,
}: {
  label: string;
  date: Date | undefined;
  onChange: (date: Date) => void;
}) {
  const [open, setOpen] = useState(false);

  return (
    <Dialog.Root open={open} onOpenChange={setOpen}>
      <Dialog.Trigger asChild>
        <button type="button" className="customer-button w-full justify-start">
          {label}: {date ? dateLabel.format(date) : "Chọn ngày"}
        </button>
      </Dialog.Trigger>
      <Dialog.Portal>
        <Dialog.Overlay className="fixed inset-0 z-40 bg-ink/35" />
        <Dialog.Content
          aria-describedby={undefined}
          className="search-calendar fixed top-1/2 left-1/2 z-50 max-h-[90dvh] w-max max-w-[calc(100vw-2rem)] -translate-1/2 overflow-y-auto rounded-2xl bg-white p-4 shadow-lg"
        >
          <div className="mb-3 flex items-center justify-between gap-4">
            <Dialog.Title className="font-bold">{label}</Dialog.Title>
            <Dialog.Close asChild>
              <button type="button" className="customer-button">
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
