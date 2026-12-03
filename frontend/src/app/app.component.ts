import { Component, OnInit } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { ProductionEntry } from './models/production-entry.model';
import { ProductionEntryService } from './services/production-entry.service';

@Component({
  selector: 'app-root',
  templateUrl: './app.component.html',
  styleUrls: ['./app.component.css']
})
export class AppComponent implements OnInit {
  readonly machines: string[] = ['IMM-01', 'IMM-02', 'IMM-03'];

  filterMachineId = 'IMM-01';
  filterShiftDate = '2026-12-04';

  entries: ProductionEntry[] = [];
  loading = false;
  submitting = false;

  editingEntryId: string | null = null;
  formEntry: ProductionEntry = this.createEmptyEntry();

  statusMessage = '';
  errorMessage = '';

  constructor(private entryService: ProductionEntryService) {}

  ngOnInit(): void {
    this.loadEntries();
  }

  loadEntries(): void {
    this.loading = true;
    this.errorMessage = '';
    this.entryService.listEntries(this.filterMachineId, this.filterShiftDate).subscribe({
      next: (data) => {
        this.entries = data || [];
        this.loading = false;
      },
      error: (err: HttpErrorResponse) => {
        this.loading = false;
        this.errorMessage = this.formatError(err, 'Failed to load production entries.');
      }
    });
  }

  onSubmit(): void {
    this.errorMessage = '';
    this.statusMessage = '';

    const payload: ProductionEntry = {
      machineId: this.formEntry.machineId,
      shiftDate: this.formEntry.shiftDate,
      hour: Number(this.formEntry.hour),
      producedQty: Number(this.formEntry.producedQty),
      rejectedQty: Number(this.formEntry.rejectedQty)
    };

    this.submitting = true;

    if (this.editingEntryId) {
      this.entryService.updateEntry(this.editingEntryId, payload).subscribe({
        next: () => {
          this.submitting = false;
          this.statusMessage = `Updated entry ${this.editingEntryId}.`;
          this.cancelEdit();
          this.loadEntries();
        },
        error: (err: HttpErrorResponse) => {
          this.submitting = false;
          this.errorMessage = this.formatError(err, 'Failed to update entry.');
        }
      });
    } else {
      this.entryService.createEntry(payload).subscribe({
        next: (created) => {
          this.submitting = false;
          this.statusMessage = `Created entry${created && created.entryId ? ' (' + created.entryId + ')' : ''}.`;
          this.resetFormKeepFilter();
          this.loadEntries();
        },
        error: (err: HttpErrorResponse) => {
          this.submitting = false;
          this.errorMessage = this.formatError(err, 'Failed to create entry.');
        }
      });
    }
  }

  startEdit(entry: ProductionEntry): void {
    this.errorMessage = '';
    this.statusMessage = '';
    this.editingEntryId = entry.entryId || null;
    this.formEntry = {
      entryId: entry.entryId,
      machineId: entry.machineId,
      shiftDate: entry.shiftDate,
      hour: entry.hour,
      producedQty: entry.producedQty,
      rejectedQty: entry.rejectedQty
    };
  }

  cancelEdit(): void {
    this.editingEntryId = null;
    this.resetFormKeepFilter();
  }

  deleteEntry(entry: ProductionEntry): void {
    if (!entry.entryId) {
      return;
    }
    this.errorMessage = '';
    this.statusMessage = '';
    this.entryService.deleteEntry(entry.entryId).subscribe({
      next: () => {
        if (this.editingEntryId === entry.entryId) {
          this.cancelEdit();
        }
        this.statusMessage = `Deleted entry ${entry.entryId}.`;
        this.loadEntries();
      },
      error: (err: HttpErrorResponse) => {
        this.errorMessage = this.formatError(err, 'Failed to delete entry.');
      }
    });
  }

  get totalProduced(): number {
    return this.entries.reduce((sum, item) => sum + (Number(item.producedQty) || 0), 0);
  }

  get totalRejected(): number {
    return this.entries.reduce((sum, item) => sum + (Number(item.rejectedQty) || 0), 0);
  }

  get netGoodQty(): number {
    return this.totalProduced - this.totalRejected;
  }

  private createEmptyEntry(): ProductionEntry {
    return {
      machineId: this.filterMachineId || 'IMM-01',
      shiftDate: this.filterShiftDate || '2026-12-04',
      hour: 0,
      producedQty: 0,
      rejectedQty: 0
    };
  }

  private resetFormKeepFilter(): void {
    this.formEntry = {
      machineId: this.filterMachineId,
      shiftDate: this.filterShiftDate,
      hour: 0,
      producedQty: 0,
      rejectedQty: 0
    };
  }

  private formatError(err: HttpErrorResponse, fallback: string): string {
    if (err.status === 0) {
      return 'Cannot reach backend at http://localhost:8080. Ensure Main.java is running.';
    }
    if (typeof err.error === 'string' && err.error.trim().length > 0) {
      return `${err.status}: ${err.error}`;
    }
    if (err.error && typeof err.error === 'object') {
      const msg = (err.error as { message?: string; error?: string }).message
        || (err.error as { message?: string; error?: string }).error;
      if (msg) {
        return `${err.status}: ${msg}`;
      }
    }
    return `${err.status ? err.status + ': ' : ''}${err.message || fallback}`;
  }
}
