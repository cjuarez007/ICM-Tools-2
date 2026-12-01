import { Component, OnDestroy } from '@angular/core';
import { Subscription } from 'rxjs';
import { ImportFormState } from '../../shared.models';
import { SharedService } from '../../shared.service';

@Component({
  selector: 'app-import-status',
  standalone: false,
  templateUrl: './import-status.html',
  styleUrl: './import-status.css',
})
export class ImportStatus implements OnDestroy {
  state: ImportFormState = {
    status: 'newfile',
    progress: 0,
  };

  private readonly subscription: Subscription;

  constructor(private readonly sharedService: SharedService) {
    this.subscription = this.sharedService.formState$.subscribe((state) => {
      this.state = state;
    });
  }

  ngOnDestroy(): void {
    this.subscription.unsubscribe();
  }
}
