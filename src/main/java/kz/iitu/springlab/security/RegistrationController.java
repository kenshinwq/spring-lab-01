package kz.iitu.springlab.security;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/register")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @GetMapping
    public String showForm(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new RegisterForm());
        }
        return "register";
    }

    @PostMapping
    public String processRegistration(@Valid @ModelAttribute("form") RegisterForm form,
                                      BindingResult binding,
                                      HttpServletResponse response,
                                      RedirectAttributes redirect) {
        if (!form.getPassword().isEmpty() && !form.getPassword().equals(form.getConfirmPassword())) {
            binding.rejectValue("confirmPassword", "password.mismatch", "Passwords do not match");
        }

        if (binding.hasErrors()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return "register";
        }

        try {
            AppUser created = registrationService.register(form.getUsername(), form.getPassword());
            redirect.addFlashAttribute("registeredUsername", created.getUsername());
            return "redirect:/register?registered";
        } catch (DuplicateUsernameException ex) {
            binding.rejectValue("username", "username.duplicate",
                    "Username '" + ex.getUsername() + "' is already taken");
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            return "register";
        }
    }
}
