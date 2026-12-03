import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ProductionEntry } from '../models/production-entry.model';

@Injectable({
  providedIn: 'root'
})
export class ProductionEntryService {
  private readonly baseUrl = 'http://localhost:8080/entries';

  constructor(private http: HttpClient) {}

  listEntries(machineId: string, shiftDate: string): Observable<ProductionEntry[]> {
    const params = new HttpParams()
      .set('machineId', machineId)
      .set('date', shiftDate);
    return this.http.get<ProductionEntry[]>(this.baseUrl, { params });
  }

  createEntry(entry: ProductionEntry): Observable<ProductionEntry> {
    return this.http.post<ProductionEntry>(this.baseUrl, entry);
  }

  updateEntry(entryId: string, entry: ProductionEntry): Observable<ProductionEntry> {
    return this.http.put<ProductionEntry>(`${this.baseUrl}/${encodeURIComponent(entryId)}`, entry);
  }

  deleteEntry(entryId: string): Observable<any> {
    return this.http.delete(`${this.baseUrl}/${encodeURIComponent(entryId)}`);
  }
}
