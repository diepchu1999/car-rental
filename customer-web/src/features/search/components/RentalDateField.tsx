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
  today,
  minDay,
  maxDay,
  invalid,
  onChange,
}: {
  id: string;
  label: string;
  date: Date | undefined;
  today: Date;
  minDay?: Date;
  maxDay?: Date;
  invalid: boolean;
  onChange: (date: Date) => void;
}) {
  const [open, setOpen] = useState(false);
  const first = minDay && minDay > today ? minDay : today;
  // Nếu URL cũ có ngày trả đã qua, vẫn cho khách chọn lại ngày nhận.
  const last = maxDay && maxDay >= today ? maxDay : undefined;
  const selected =
    date && date >= first && (!last || date <= last) ? date : undefined;

  function select(day: Date) {
    onChange(day);
    setOpen(false);
  }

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
        <Dialog.Overlay className="ui-dialog-overlay z-70" />
        <Dialog.Content className="ui-dialog search-calendar fixed top-1/2 left-1/2 z-80 max-h-[90dvh] w-max max-w-[calc(100vw-2rem)] -translate-1/2 overflow-y-auto p-3">
          <div className="mb-3 flex items-center justify-between gap-4">
            <Dialog.Title className="font-bold">{label}</Dialog.Title>
            <Dialog.Close asChild>
              <button type="button" className="ui-button">
                Đóng
              </button>
            </Dialog.Close>
          </div>
          <DayPicker
            key={today.getTime()}
            mode="single"
            required
            locale={vi}
            timeZone={vietnamTimeZone}
            today={today}
            startMonth={first}
            endMonth={last}
            defaultMonth={selected ?? first}
            disabled={
              last ? [{ before: first }, { after: last }] : { before: first }
            }
            selected={selected}
            labels={{
              labelNav: () => "Điều hướng lịch",
              labelPrevious: () => "Tháng trước",
              labelNext: () => "Tháng sau",
              labelDayButton: (day, { today, selected }) =>
                `${calendarDayLabel.format(day)}${today ? ", hôm nay" : ""}${selected ? ", đã chọn" : ""}`,
            }}
            onSelect={select}
          />
          <div className="mt-3 flex items-center justify-between gap-2 border-t border-line pt-3">
            <Dialog.Description className="text-sm text-muted">
              {last
                ? `Nhận xe chậm nhất ${vietnamDateLabel(last)}`
                : minDay && minDay >= today
                  ? `Trả xe từ ${vietnamDateLabel(first)}`
                  : "Theo giờ Việt Nam"}
            </Dialog.Description>
            <button
              type="button"
              className="ui-button shrink-0 disabled:cursor-not-allowed disabled:opacity-50"
              disabled={first > today}
              onClick={() => select(today)}
            >
              <SearchIcon name="calendar" size={16} />
              Hôm nay
            </button>
          </div>
        </Dialog.Content>
      </Dialog.Portal>
    </Dialog.Root>
  );
}
