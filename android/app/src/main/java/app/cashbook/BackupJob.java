package app.cashbook;

import android.app.job.JobParameters;
import android.app.job.JobService;

/** The hourly run that copies the book to the chosen backup file. */
public class BackupJob extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            Backup.run(getApplicationContext(), false);
            jobFinished(params, false);
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) { return true; }
}
