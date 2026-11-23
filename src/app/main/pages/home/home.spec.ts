import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MainModule } from '../../main-module';
import { Home } from './home';

describe('Home', () => {
  let fixture: ComponentFixture<Home>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MainModule],
    }).compileComponents();

    fixture = TestBed.createComponent(Home);
    fixture.detectChanges();
  });

  it('renders the welcome card without the debug table', () => {
    expect(fixture.nativeElement.textContent).toContain(
      'Bienvenido. Esta es la pantalla inicial del modulo main.',
    );
    expect(fixture.nativeElement.querySelector('.debug-data')).toBeNull();
  });
});
